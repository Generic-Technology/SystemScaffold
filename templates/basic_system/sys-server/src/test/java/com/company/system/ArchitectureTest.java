package com.company.system;

import com.company.system.domain.repository.DomainRepository;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

@AnalyzeClasses(packagesOf = ArchitectureTest.class, importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {
    private static final String ROOT = ArchitectureTest.class.getPackageName();

    // 替换示例业务时，API、适配和基础设施包可能暂时为空。
    @ArchTest
    static final ArchRule layerDependencies = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("Domain").definedBy(ROOT + ".domain..")
            .layer("Application").definedBy(ROOT + ".application..")
            .optionalLayer("API").definedBy(ROOT + ".api..")
            .optionalLayer("API Impl").definedBy(ROOT + ".apiimpl..")
            .optionalLayer("Infra").definedBy(ROOT + ".infra..")
            .layer("Server").definedBy(ROOT + ".server..")
            .whereLayer("Domain").mayNotAccessAnyLayer()
            .whereLayer("Application").mayOnlyAccessLayers("Domain")
            .whereLayer("API").mayNotAccessAnyLayer()
            .whereLayer("API Impl").mayOnlyAccessLayers("API", "Application", "Domain")
            .whereLayer("Infra").mayOnlyAccessLayers("Application", "Domain");

    @ArchTest
    static final ArchRule apiUsesApplicationContracts = noClasses()
            .that().resideInAPackage(ROOT + ".apiimpl..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    ROOT + ".application.service..impl..", ROOT + ".domain.repository..")
            .because("API 适配层应通过应用服务接口调用业务，不能直接依赖服务实现或仓储")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule repositoryImplementations = classes()
            .that().areAssignableTo(DomainRepository.class).and().areNotInterfaces()
            .should().resideInAPackage(ROOT + ".infra..")
            .because("仓储实现属于基础设施层")
            .allowEmptyShould(true);
}
