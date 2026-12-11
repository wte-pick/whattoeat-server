package com.rubp.whattoeat.server.feature.account.data;

import com.rubp.whattoeat.server.feature.account.domain.AccountStatus;
import com.rubp.whattoeat.server.feature.account.domain.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<AccountEntry, Long> {
    Optional<AccountEntry> findByUsername(String username);

    Optional<AccountEntry> findByEmailHmac(byte[] emailHmac);

    boolean existsByEmailHmac(byte[] emailHmac);

    @Query("""
            select account.role
            from AccountEntry account
            where account.id = :id
              and account.status = :status
            """)
    Optional<Role> findRoleByIdAndStatus(
            @Param("id") long id,
            @Param("status") AccountStatus status
    );

}
