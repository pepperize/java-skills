package com.acme.contacts.web;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import static com.tngtech.archunit.base.DescribedPredicate.describe;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ProblemDetailFactoryPolicyTest {

    private static final String SERVICE_WEB_PACKAGE = "com.acme.contacts.web";

    private static final ArchRule USE_ACME_PROBLEM_FACTORY = noClasses()
            .that().resideInAPackage(SERVICE_WEB_PACKAGE + "..")
            .should().callMethodWhere(describe("a direct ProblemDetail factory call", call ->
                    call.getTarget().getOwner().isEquivalentTo(ProblemDetail.class)
                            && (call.getName().equals("forStatus") || call.getName().equals("forStatusAndDetail"))))
            .because("service web code uses AcmeProblemFactory to preserve the published error contract");

    @Test
    void givenProductionWebClasses_shouldHaveNoDirectFactoryCalls() {
        var webClasses = new ClassFileImporter()
                .withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages(SERVICE_WEB_PACKAGE);

        USE_ACME_PROBLEM_FACTORY.check(webClasses);
    }

    @Test
    void givenDirectSpringFactoryCalls_shouldReportBothBypasses() {
        var bypassFixture = new ClassFileImporter().importClasses(DirectFactoryCalls.class);

        var actual = USE_ACME_PROBLEM_FACTORY.evaluate(bypassFixture).getFailureReport();

        assertEquals(2, actual.getDetails().size(), actual::toString);
    }

    private static class DirectFactoryCalls {

        ProblemDetail createInvalidRequest() {
            return ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        }

        ProblemDetail createInvalidRequestWithDetail() {
            return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Invalid request");
        }
    }
}
