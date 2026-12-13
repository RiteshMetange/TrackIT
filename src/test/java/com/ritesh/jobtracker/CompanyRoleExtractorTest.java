package com.ritesh.jobtracker;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CompanyRoleExtractorTest {
    private final CompanyRoleExtractor extractor = new CompanyRoleExtractor();

    @Test
    void extractsCompanyAndRoleFromYashSample() {
        EmailRecord email = new EmailRecord(
                "",
                "YASH Technologies-Talent Acquisition",
                "no-reply@yash.com",
                "YASH Technologies : Application Success: Contractor - SAP ABAP, SAP ABAP, (66572)",
                "");

        CompanyRoleExtractor.CompanyRole result = extractor.extract(email);

        assertEquals("YASH Technologies", result.company());
        assertEquals("Contractor - SAP ABAP", result.role());
    }

    @Test
    void fallsBackToSenderDomainForGenericNames() {
        String company = extractor.extractCompany("Careers", "no-reply@example-tech.com");

        assertEquals("Example Tech", company);
    }

    @Test
    void extractsCompanyFromCareersAtDeloitteSender() {
        String company = extractor.extractCompany("Careers at Deloitte", "careers@deloitte.com");

        assertEquals("Deloitte", company);
    }

    @Test
    void discardsSingleGenericCompanyAndFallsBackToDomain() {
        String company = extractor.extractCompany("Computers", "no-reply@somecompany.com");

        assertEquals("Somecompany", company);
    }

    @Test
    void keepsTeamComputersAsCompanyName() {
        String company = extractor.extractCompany("Team Computers", "social@teamcomputers.com");

        assertEquals("Team Computers", company);
    }

    @Test
    void doesNotUseWorkdayAsCompanyForAtsSender() {
        String company = extractor.extractCompany("Workday", "deloitte@myworkday.com");

        assertEquals("Deloitte", company);
    }

    @Test
    void extractsRoleFromApplyingForSubject() {
        String role = extractor.extractRole("Thank you for applying for Associate Software Engineer at Deloitte");

        assertEquals("Associate Software Engineer", role);
    }

    @Test
    void extractsIndeedApplicationRoleCompanyAndSource() {
        EmailRecord email = new EmailRecord(
                "",
                "Indeed Apply",
                "indeedapply@indeed.com",
                "Indeed Application: SAP ABAP Trainee",
                "");

        CompanyRoleExtractor.CompanyRole result = extractor.extract(email, Source.from(email));

        assertEquals(Source.INDEED, Source.from(email));
        assertEquals("SAP ABAP Trainee", result.role());
        assertEquals("Unknown", result.company());
    }

    @Test
    void extractsWorkdayCompanyAndSource() {
        EmailRecord email = new EmailRecord(
                "",
                "",
                "gea@myworkday.com",
                "Thank You For Your Application",
                "");

        CompanyRoleExtractor.CompanyRole result = extractor.extract(email, Source.from(email));

        assertEquals(Source.WORKDAY, Source.from(email));
        assertEquals("GEA", result.company());
    }

    @Test
    void extractsDirectApplicationPositionRoleAndCompany() {
        EmailRecord email = new EmailRecord(
                "",
                "",
                "hr.recruitment@henkel.com",
                "Your application for the position Junior SAP consultant at Henkel",
                "");

        CompanyRoleExtractor.CompanyRole result = extractor.extract(email, Source.from(email));

        assertEquals(Source.COMPANY, Source.from(email));
        assertEquals("Junior SAP consultant", result.role());
        assertEquals("Henkel", result.company());
    }

    @Test
    void extractsSentApplicationRoleAndSource() {
        EmailRecord email = new EmailRecord(
                "",
                "Ritesh Sunil Metange",
                "ritesh@example.com",
                "HR Team",
                "hr@examplecorp.com",
                "Application for SAP ABAP Developer (Fresher) - Ritesh Sunil Metange",
                "",
                "ritesh@example.com",
                "Ritesh Sunil Metange");

        CompanyRoleExtractor.CompanyRole result = extractor.extract(email, Source.from(email));

        assertEquals(Source.SENT, Source.from(email));
        assertEquals("SAP ABAP Developer (Fresher)", result.role());
    }

    @Test
    void rejectsShortLowConfidenceSnippetRoleWithoutJobWord() {
        String role = extractor.extractRole("", "the position of SAP Certified");

        assertEquals("Unknown", role);
    }

    @Test
    void marksSnippetRoleAsLowConfidenceWhenItLooksLikeAJob() {
        String role = extractor.extractRole("", "the position of Associate ABAP Developer");

        assertEquals("Associate ABAP Developer (?)", role);
    }

    @Test
    void returnsUnknownRoleWhenSubjectHasNoRoleSignal() {
        String role = extractor.extractRole("Thank you for applying");

        assertEquals("Unknown", role);
    }
}
