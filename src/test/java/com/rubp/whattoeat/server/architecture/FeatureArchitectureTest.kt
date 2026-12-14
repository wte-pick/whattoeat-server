package com.rubp.whattoeat.server.architecture

import com.tngtech.archunit.base.DescribedPredicate.describe
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.junit.AnalyzeClasses
import com.tngtech.archunit.junit.ArchTest
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.conditions.ArchConditions.onlyHaveDependenciesWhere
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices

private const val ROOT = "com.rubp.whattoeat.server"
private const val FEATURE = "$ROOT.feature"
private const val CONTROLLERS = "$FEATURE.*.controller.."

@AnalyzeClasses(packages = [ROOT], importOptions = [ImportOption.DoNotIncludeTests::class])
class FeatureArchitectureTest {
    @ArchTest
    val featuresShouldBeFreeOfCycles: ArchRule = slices()
        .matching("$FEATURE.(*)..")
        .should().beFreeOfCycles()

    @ArchTest
    val controllersShouldNotDependOnData: ArchRule = noClasses()
        .that().resideInAPackage(CONTROLLERS)
        .should().dependOnClassesThat().resideInAPackage("$FEATURE.*.data..")

    @ArchTest
    val controllersShouldOnlyAccessOwnFeatureServices: ArchRule = classes()
        .that().resideInAPackage(CONTROLLERS)
        .should(onlyAccessOwnFeatureLayer("service"))

    @ArchTest
    val coreShouldNotDependOnFeatures: ArchRule = noClasses()
        .that().resideInAPackage("$ROOT.core..")
        .should().dependOnClassesThat().resideInAPackage("$FEATURE..")
}

// Feature 内的测试也应通过其他模块的公开接口访问数据。
@AnalyzeClasses(packages = [FEATURE])
class FeatureDataBoundaryTest {
    @ArchTest
    val featuresShouldNotAccessOtherFeaturesData: ArchRule = classes()
        .that().resideInAPackage("$FEATURE.*..")
        .should(onlyAccessOwnFeatureLayer("data"))
}

private fun onlyAccessOwnFeatureLayer(layer: String): ArchCondition<JavaClass> {
    val targetLayer = resideInAPackage("$FEATURE.*.$layer..")
    return onlyHaveDependenciesWhere(
        describe("$layer dependencies stay within the same feature") { dependency ->
            val target = dependency.targetClass
            !targetLayer.test(target) || dependency.originClass.featureName() == target.featureName()
        }
    )
}

private fun JavaClass.featureName(): String =
    packageName.substringAfter("$FEATURE.").substringBefore('.')
