package com.rubp.whattoeat.server.architecture

import com.rubp.whattoeat.server.WhattoeatServerApplication
import com.rubp.whattoeat.server.core.json.JsonId
import com.rubp.whattoeat.server.core.json.JsonIdCollection
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationDetails
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationPayload
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.junit.AnalyzeClasses
import com.tngtech.archunit.junit.ArchTest
import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields

@AnalyzeClasses(
    packagesOf = [WhattoeatServerApplication::class],
    importOptions = [ImportOption.DoNotIncludeTests::class]
)
class JsonIdArchitectureTest {

    @ArchTest
    val singleIdShouldUseJsonId: ArchRule = fields()
        .that().areDeclaredInClassesThat().haveSimpleNameEndingWith("Response")
        .or().areDeclaredInClassesThat().haveSimpleNameEndingWith("Brief")
        .or().areDeclaredInClassesThat().areAssignableTo(ModerationPayload::class.java)
        .or().areDeclaredInClassesThat().belongToAnyOf(ModerationDetails::class.java)
        .and().haveNameMatching("id|.*Id")
        .should().beAnnotatedWith(JsonId::class.java)

    @ArchTest
    val idListShouldUseJsonIdCollection: ArchRule = fields()
        .that().areDeclaredInClassesThat().haveSimpleNameEndingWith("Response")
        .or().areDeclaredInClassesThat().haveSimpleNameEndingWith("Brief")
        .or().areDeclaredInClassesThat().areAssignableTo(ModerationPayload::class.java)
        .or().areDeclaredInClassesThat().belongToAnyOf(ModerationDetails::class.java)
        .and().haveNameMatching("ids|.*Ids")
        .should().beAnnotatedWith(JsonIdCollection::class.java)
}
