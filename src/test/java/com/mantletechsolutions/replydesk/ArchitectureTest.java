package com.mantletechsolutions.replydesk;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.mantletechsolutions.replydesk.shared.BusinessId;
import com.mantletechsolutions.replydesk.shared.OwnerScoped;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rule 1 in the build: owner data is reached only through @OwnerScoped repositories, and every
 * public method there takes the BusinessId of the logged-in owner.
 */
@AnalyzeClasses(packages = "com.mantletechsolutions.replydesk", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule ownerRepositoriesTakeABusinessId = methods()
            .that().areDeclaredInClassesThat().areAnnotatedWith(OwnerScoped.class)
            .and().arePublic()
            .should(new ArchCondition<JavaMethod>("take a BusinessId parameter") {
                @Override
                public void check(JavaMethod method, ConditionEvents events) {
                    boolean ok = method.getRawParameterTypes().stream().anyMatch(t -> t.isEquivalentTo(BusinessId.class));
                    events.add(new SimpleConditionEvent(method, ok, method.getFullName() + (ok ? " takes" : " does not take") + " a BusinessId"));
                }
            });

    @ArchTest
    static final ArchRule controllersDoNotQueryTheDatabase = noClasses()
            .that().areAnnotatedWith(RestController.class)
            .should().dependOnClassesThat().areAssignableTo(JdbcClient.class)
            .because("controllers reach data only through repositories, so rule 1 is checked in one place");
}
