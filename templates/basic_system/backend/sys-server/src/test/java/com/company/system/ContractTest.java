package com.company.system;

import com.company.system.api.Api;
import com.company.system.api.ApiRequest;
import com.company.system.api.ApiResponse;
import com.company.system.application.command.Command;
import com.company.system.application.integration.Gateway;
import com.company.system.application.query.Query;
import com.company.system.application.result.ApplicationResult;
import com.company.system.application.service.ApplicationService;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.base.DescribedPredicate.describe;
import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.ANNOTATIONS;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.INTERFACES;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.equivalentTo;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleNameEndingWith;
import static com.tngtech.archunit.lang.conditions.ArchConditions.have;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;

@AnalyzeClasses(packagesOf = ContractTest.class, importOptions = ImportOption.DoNotIncludeTests.class)
class ContractTest {
    private static final String ROOT = ContractTest.class.getPackageName();

    // 同时按包和标记查找接口，检查漏写继承声明以及放错包的契约。
    private static final DescribedPredicate<JavaClass> APIS = businessInterfaces(Api.class)
            .and(not(equivalentTo(ApiRequest.class))).and(not(equivalentTo(ApiResponse.class)));
    private static final DescribedPredicate<JavaClass> SERVICES = businessInterfaces(ApplicationService.class);
    private static final DescribedPredicate<JavaClass> GATEWAYS = businessInterfaces(Gateway.class);

    @ArchTest
    static final ArchRule apiContracts = contracts(APIS, Api.class);

    @ArchTest
    static final ArchRule serviceContracts = contracts(SERVICES, ApplicationService.class);

    @ArchTest
    static final ArchRule gatewayContracts = contracts(GATEWAYS, Gateway.class);

    @ArchTest
    static final ArchRule apiMethods = signatures(APIS, concrete(ApiRequest.class), concrete(ApiResponse.class));

    @ArchTest
    static final ArchRule serviceMethods = signatures(SERVICES,
            concrete(Command.class).or(concrete(Query.class)), concrete(ApplicationResult.class));

    @ArchTest
    static final ArchRule apiImplementations = implementations(Api.class, ROOT + ".apiimpl..");

    @ArchTest
    static final ArchRule serviceImplementations = implementations(ApplicationService.class,
            ROOT + ".application.service..impl..");

    @ArchTest
    static final ArchRule gatewayImplementations = classes()
            .that().areAssignableTo(Gateway.class).and().areNotInterfaces()
            .should().resideInAPackage(ROOT + ".infra..").andShould().implement(GATEWAYS)
            .allowEmptyShould(true);

    private static DescribedPredicate<JavaClass> businessInterfaces(Class<?> marker) {
        return INTERFACES.and(not(ANNOTATIONS)).and(not(equivalentTo(marker)))
                .and(resideInAPackage(marker.getPackageName() + "..").or(assignableTo(marker)));
    }

    private static ArchRule contracts(DescribedPredicate<JavaClass> interfaces, Class<?> marker) {
        String location = marker.getPackageName() + "..";
        String suffix = marker.getSimpleName();
        return classes().that(interfaces)
                .or(resideInAPackage(location).and(simpleNameEndingWith(suffix)).and(not(equivalentTo(marker))))
                .should().beInterfaces().andShould().beAssignableTo(marker)
                .andShould().resideInAPackage(location).andShould().haveSimpleNameEndingWith(suffix)
                .allowEmptyShould(true);
    }

    private static DescribedPredicate<JavaClass> concrete(Class<?> marker) {
        return describe("实现 " + marker.getSimpleName() + " 的具体类型",
                type -> type.isAssignableTo(marker) && !type.getModifiers().contains(JavaModifier.ABSTRACT));
    }

    // 只检查公开实例方法的顶层参数和返回值，集合中的明细对象无须实现标记接口。
    private static ArchRule signatures(DescribedPredicate<JavaClass> interfaces,
                                       DescribedPredicate<JavaClass> input,
                                       DescribedPredicate<JavaClass> output) {
        return methods().that().areDeclaredInClassesThat(interfaces).and().arePublic().and().areNotStatic()
                .should().haveRawParameterTypes(describe("单个" + input.getDescription(),
                        types -> types.size() == 1 && input.test(types.getFirst())))
                .andShould().haveRawReturnType(output)
                .allowEmptyShould(true);
    }

    private static ArchRule implementations(Class<?> marker, String location) {
        String suffix = marker.getSimpleName() + "Impl";
        DescribedPredicate<JavaClass> matchingContract = describe("与实现类去掉 Impl 后缀后同名的业务接口",
                type -> type.getAllRawInterfaces().stream().anyMatch(contract ->
                        !contract.isEquivalentTo(marker) && contract.isAssignableTo(marker)
                                && type.getSimpleName().equals(contract.getSimpleName() + "Impl")));
        return classes().that(assignableTo(marker).or(simpleNameEndingWith(suffix))).and().areNotInterfaces()
                .should().resideInAPackage(location).andShould(have(matchingContract))
                .allowEmptyShould(true);
    }
}
