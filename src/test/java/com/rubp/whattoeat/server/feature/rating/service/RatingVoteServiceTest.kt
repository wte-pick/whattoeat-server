package com.rubp.whattoeat.server.feature.rating.service

import com.rubp.whattoeat.server.feature.account.data.AccountEntry
import com.rubp.whattoeat.server.feature.account.data.AccountRepository
import com.rubp.whattoeat.server.feature.location.data.LocationEntry
import com.rubp.whattoeat.server.feature.rating.data.StallRatingEntry
import com.rubp.whattoeat.server.feature.rating.data.StallRatingRepository
import com.rubp.whattoeat.server.feature.rating.data.StallRatingVoteEntry
import com.rubp.whattoeat.server.feature.rating.data.StallRatingVoteRepository
import com.rubp.whattoeat.server.feature.rating.domain.RatingVoteType
import com.rubp.whattoeat.server.feature.rating.domain.calculateHotScore
import com.rubp.whattoeat.server.feature.rating.exception.RatingNotFoundException
import com.rubp.whattoeat.server.feature.rating.model.RatingVoteResponse
import com.rubp.whattoeat.server.feature.stall.data.StallEntry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import org.mockito.Mockito.`when`
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class RatingVoteServiceTest {
    private val stallRatingRepository = mock(StallRatingRepository::class.java)
    private val stallRatingVoteRepository = mock(StallRatingVoteRepository::class.java)
    private val accountRepository = mock(AccountRepository::class.java)
    private val now = Instant.parse("2026-12-07T10:00:00Z")
    private val service = RatingVoteService(
        stallRatingRepository,
        stallRatingVoteRepository,
        accountRepository,
        Clock.fixed(now, ZoneOffset.UTC),
        1.96,
        3.0,
        1.0
    )

    private val voterId = 10L
    private val ratingId = 30L
    private val voter = mock(AccountEntry::class.java)

    @ParameterizedTest
    @EnumSource(RatingVoteType::class)
    fun voteRating_shouldCreateVoteAndIncrementMatchingCount(voteType: RatingVoteType) {
        val rating = createRating(helpfulCount = 2L, unhelpfulCount = 1L)
        `when`(stallRatingRepository.findByIdForUpdate(ratingId)).thenReturn(rating)
        `when`(stallRatingVoteRepository.findByStallRatingIdAndVoterId(ratingId, voterId)).thenReturn(null)
        `when`(accountRepository.getReferenceById(voterId)).thenReturn(voter)

        val response = service.voteRating(voterId, ratingId, voteType)

        val expectedHelpful = if (voteType == RatingVoteType.HELPFUL) 3L else 2L
        val expectedUnhelpful = if (voteType == RatingVoteType.UNHELPFUL) 2L else 1L
        assertEquals(RatingVoteResponse(myVote = voteType, helpfulCount = expectedHelpful), response)
        assertEquals(expectedHelpful, rating.helpfulCount)
        assertEquals(expectedUnhelpful, rating.unhelpfulCount)
        assertEquals(calculateHotScore(expectedHelpful, expectedUnhelpful, 1.96, 3.0, 1.0), rating.hotScore, 1e-9)

        val voteCaptor = ArgumentCaptor.forClass(StallRatingVoteEntry::class.java)
        verify(stallRatingVoteRepository).save(voteCaptor.capture())
        val savedVote = voteCaptor.value
        assertSame(rating, savedVote.stallRating)
        assertSame(voter, savedVote.voter)
        assertEquals(voteType, savedVote.voteType)
        assertEquals(now, savedVote.createdAt)
        verify(accountRepository).getReferenceById(voterId)
    }

    @Test
    fun voteRating_shouldBeIdempotentWhenVoteTypeUnchanged() {
        val rating = createRating(helpfulCount = 2L, unhelpfulCount = 1L, hotScore = 0.123)
        val existing = existingVote(rating, RatingVoteType.HELPFUL)
        `when`(stallRatingRepository.findByIdForUpdate(ratingId)).thenReturn(rating)
        `when`(stallRatingVoteRepository.findByStallRatingIdAndVoterId(ratingId, voterId)).thenReturn(existing)

        val response = service.voteRating(voterId, ratingId, RatingVoteType.HELPFUL)

        assertEquals(RatingVoteResponse(myVote = RatingVoteType.HELPFUL, helpfulCount = 2L), response)
        assertEquals(2L, rating.helpfulCount)
        assertEquals(1L, rating.unhelpfulCount)
        assertEquals(0.123, rating.hotScore)
        verify(stallRatingVoteRepository).findByStallRatingIdAndVoterId(ratingId, voterId)
        verifyNoMoreInteractions(stallRatingVoteRepository)
        verifyNoInteractions(accountRepository)
    }

    @ParameterizedTest
    @CsvSource("HELPFUL,UNHELPFUL", "UNHELPFUL,HELPFUL")
    fun voteRating_shouldSwitchVoteAndSwapCounts(oldType: RatingVoteType, newType: RatingVoteType) {
        val rating = createRating(helpfulCount = 2L, unhelpfulCount = 1L)
        val existing = existingVote(rating, oldType)
        `when`(stallRatingRepository.findByIdForUpdate(ratingId)).thenReturn(rating)
        `when`(stallRatingVoteRepository.findByStallRatingIdAndVoterId(ratingId, voterId)).thenReturn(existing)

        val response = service.voteRating(voterId, ratingId, newType)

        val expectedHelpful = if (newType == RatingVoteType.HELPFUL) 3L else 1L
        val expectedUnhelpful = if (newType == RatingVoteType.UNHELPFUL) 2L else 0L
        assertEquals(RatingVoteResponse(myVote = newType, helpfulCount = expectedHelpful), response)
        assertEquals(newType, existing.voteType)
        assertEquals(expectedHelpful, rating.helpfulCount)
        assertEquals(expectedUnhelpful, rating.unhelpfulCount)
        assertEquals(calculateHotScore(expectedHelpful, expectedUnhelpful, 1.96, 3.0, 1.0), rating.hotScore, 1e-9)
        verify(stallRatingVoteRepository).findByStallRatingIdAndVoterId(ratingId, voterId)
        verifyNoMoreInteractions(stallRatingVoteRepository)
        verifyNoInteractions(accountRepository)
    }

    @ParameterizedTest
    @EnumSource(RatingVoteType::class)
    fun removeVote_shouldDeleteVoteAndDecrementMatchingCount(existingType: RatingVoteType) {
        val rating = createRating(helpfulCount = 2L, unhelpfulCount = 1L)
        val existing = existingVote(rating, existingType)
        `when`(stallRatingRepository.findByIdForUpdate(ratingId)).thenReturn(rating)
        `when`(stallRatingVoteRepository.findByStallRatingIdAndVoterId(ratingId, voterId)).thenReturn(existing)

        val response = service.removeVote(voterId, ratingId)

        val expectedHelpful = if (existingType == RatingVoteType.HELPFUL) 1L else 2L
        val expectedUnhelpful = if (existingType == RatingVoteType.UNHELPFUL) 0L else 1L
        assertEquals(RatingVoteResponse(myVote = null, helpfulCount = expectedHelpful), response)
        assertEquals(expectedHelpful, rating.helpfulCount)
        assertEquals(expectedUnhelpful, rating.unhelpfulCount)
        assertEquals(calculateHotScore(expectedHelpful, expectedUnhelpful, 1.96, 3.0, 1.0), rating.hotScore, 1e-9)
        verify(stallRatingVoteRepository).delete(existing)
        verifyNoInteractions(accountRepository)
    }

    @Test
    fun removeVote_shouldBeIdempotentWhenNoVoteExists() {
        val rating = createRating(helpfulCount = 2L, unhelpfulCount = 1L, hotScore = 0.123)
        `when`(stallRatingRepository.findByIdForUpdate(ratingId)).thenReturn(rating)
        `when`(stallRatingVoteRepository.findByStallRatingIdAndVoterId(ratingId, voterId)).thenReturn(null)

        val response = service.removeVote(voterId, ratingId)

        assertEquals(RatingVoteResponse(myVote = null, helpfulCount = 2L), response)
        assertEquals(2L, rating.helpfulCount)
        assertEquals(1L, rating.unhelpfulCount)
        assertEquals(0.123, rating.hotScore)
        verify(stallRatingVoteRepository).findByStallRatingIdAndVoterId(ratingId, voterId)
        verifyNoMoreInteractions(stallRatingVoteRepository)
        verifyNoInteractions(accountRepository)
    }

    @Test
    fun voteAndRemove_shouldRejectMissingOrInactiveStallRating() {
        for (candidate in listOf<StallRatingEntry?>(null, createRating(active = false))) {
            `when`(stallRatingRepository.findByIdForUpdate(ratingId)).thenReturn(candidate)
            assertThrows(RatingNotFoundException::class.java) {
                service.voteRating(voterId, ratingId, RatingVoteType.HELPFUL)
            }
            assertThrows(RatingNotFoundException::class.java) {
                service.removeVote(voterId, ratingId)
            }
        }

        verifyNoInteractions(stallRatingVoteRepository, accountRepository)
    }

    @Test
    fun calculateHotScore_shouldOrderVotesAroundZeroBaseline() {
        val baselineZero = calculateHotScore(0L, 0L, 1.96, 3.0, 1.0)
        val highPositive = calculateHotScore(10L, 0L, 1.96, 3.0, 1.0)
        val singlePositive = calculateHotScore(1L, 0L, 1.96, 3.0, 1.0)
        val splitVotes = calculateHotScore(10L, 10L, 1.96, 3.0, 1.0)
        val heavyDisputed = calculateHotScore(10L, 20L, 1.96, 3.0, 1.0)
        val selfVoteMobbed = calculateHotScore(1L, 20L, 1.96, 3.0, 1.0)
        val singleNegative = calculateHotScore(0L, 1L, 1.96, 3.0, 1.0)
        val unprioredNegative = calculateHotScore(0L, 10L, 1.96, 0.0, 0.0)

        assertEquals(0.0, baselineZero)
        assertTrue(highPositive > singlePositive && singlePositive > 0.0)
        assertTrue(splitVotes > 0.0)
        assertTrue(heavyDisputed < 0.0)
        assertTrue(selfVoteMobbed < 0.0)
        assertTrue(singleNegative < 0.0)
        assertEquals(0.0, unprioredNegative)
    }

    private fun createRating(
        helpfulCount: Long = 0L,
        unhelpfulCount: Long = 0L,
        hotScore: Double = 0.0,
        active: Boolean = true
    ): StallRatingEntry {
        val stall = StallEntry(
            id = 20L, slot = 1, name = "面馆", location = mock(LocationEntry::class.java), active = active
        )
        return StallRatingEntry(
            id = ratingId,
            stall = stall,
            commenter = mock(AccountEntry::class.java),
            score = 4.5,
            createdAt = now.minusSeconds(300),
            helpfulCount = helpfulCount,
            unhelpfulCount = unhelpfulCount,
            hotScore = hotScore
        )
    }

    private fun existingVote(rating: StallRatingEntry, voteType: RatingVoteType): StallRatingVoteEntry {
        return StallRatingVoteEntry(
            id = 40L,
            stallRating = rating,
            voter = voter,
            voteType = voteType,
            createdAt = now.minusSeconds(60)
        )
    }
}
