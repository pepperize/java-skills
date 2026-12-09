package com.acme.contacts.web;

import com.acme.platform.web.AcmeProblemFactory;
import com.acme.platform.web.AcmeProblemFactoryV2;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertAll;

class ContactValidationAdviceTest {

    @Test
    void givenRouteAudience_shouldUseOnlyTheApprovedFactory() {
        var staff = "staff".equals(System.getProperty("acme.fixture.audience"));
        var approved = staff ? AcmeProblemFactoryV2.class : AcmeProblemFactory.class;
        var excluded = staff ? AcmeProblemFactory.class : AcmeProblemFactoryV2.class;
        var advice = new ClassFileImporter().importClasses(ContactValidationAdvice.class);
        var packageName = ContactValidationAdvice.class.getPackageName();
        var usesApprovedFactory = classes().that().resideInAPackage(packageName)
                .should().callMethod(approved, "createInvalidRequest", String.class);
        var avoidsOtherFactory = noClasses().that().resideInAPackage(packageName)
                .should().callMethod(excluded, "createInvalidRequest", String.class);

        assertAll(() -> usesApprovedFactory.check(advice), () -> avoidsOtherFactory.check(advice));
    }
}
