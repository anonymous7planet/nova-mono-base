package com.nova.base.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import jakarta.persistence.Entity;
import org.springframework.data.repository.Repository;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

/**
 * 패키지 구조 규칙. 규칙을 어기는 코드가 들어오면 테스트가 실패한다.
 * <pre>
 * controller → service → repository   (한 방향으로만)
 * domain     → global                 (global 은 domain 을 모름)
 * auth       → member                 (member 는 auth·file 을 모름)
 * </pre>
 * 새 도메인을 추가할 때도 같은 패키지 이름(controller, service, repository, entity, dto)을 쓰면 자동으로 검사된다.
 */
@AnalyzeClasses(packages = "com.nova.base", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    // ── 계층 ─────────────────────────────────────────────

    @ArchTest
    static final ArchRule controller_는_repository_를_직접_쓰지_않는다 = noClasses()
            .that()
            .resideInAPackage("..controller..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..repository..")
            .because("컨트롤러는 서비스를 통해서만 데이터에 접근한다");

    @ArchTest
    static final ArchRule service_는_controller_를_모른다 = noClasses()
            .that()
            .resideInAPackage("..service..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..controller..");

    @ArchTest
    static final ArchRule repository_는_service_와_controller_를_모른다 = noClasses()
            .that()
            .resideInAPackage("..repository..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..service..", "..controller..");

    @ArchTest
    static final ArchRule 엔티티는_web_계층을_모른다 = noClasses()
            .that()
            .areAnnotatedWith(Entity.class)
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..controller..", "..dto..", "org.springframework.web..");

    // ── 모듈 방향 ────────────────────────────────────────

    @ArchTest
    static final ArchRule global_은_domain_을_모른다 = noClasses()
            .that()
            .resideInAPackage("com.nova.base.global..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("com.nova.base.domain..")
            .because("global 은 어느 프로젝트에나 가져다 쓸 수 있는 공통 코드여야 한다");

    @ArchTest
    static final ArchRule member_는_다른_도메인을_모른다 = noClasses()
            .that()
            .resideInAPackage("com.nova.base.domain.member..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("com.nova.base.domain.auth..", "com.nova.base.domain.file..")
            .because("회원은 기본 도메인이다. 다른 도메인에 알릴 일은 이벤트(MemberDeletedEvent)로 보낸다");

    @ArchTest
    static final ArchRule file_은_다른_도메인을_모른다 = noClasses()
            .that()
            .resideInAPackage("com.nova.base.domain.file..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("com.nova.base.domain.auth..", "com.nova.base.domain.member..");

    // ── 이름·위치 ────────────────────────────────────────

    @ArchTest
    static final ArchRule RestController_는_controller_패키지에_Controller_로_끝난다 = classes()
            .that()
            .areAnnotatedWith(RestController.class)
            .should()
            .resideInAPackage("..controller..")
            .orShould()
            .resideInAPackage("com.nova.base.global..")
            .andShould()
            .haveSimpleNameEndingWith("Controller");

    @ArchTest
    static final ArchRule Service_는_service_패키지에_있다 =
            classes().that().areAnnotatedWith(Service.class).should().resideInAPackage("..service..");

    @ArchTest
    static final ArchRule Repository_는_repository_패키지에_있다 = classes()
            .that()
            .areAssignableTo(Repository.class)
            .and()
            .areInterfaces()
            .should()
            .resideInAPackage("..repository..");

    @ArchTest
    static final ArchRule 엔티티는_entity_패키지에_있다 =
            classes().that().areAnnotatedWith(Entity.class).should().resideInAPackage("..entity..");

    // ── 코딩 규칙 ────────────────────────────────────────

    @ArchTest
    static final ArchRule 필드_주입_금지_생성자_주입_사용 = NO_CLASSES_SHOULD_USE_FIELD_INJECTION;

    @ArchTest
    static final ArchRule System_out_금지_로거_사용 = NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

    @ArchTest
    static final ArchRule java_util_logging_금지 = NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;
}
