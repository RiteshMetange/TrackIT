package com.ritesh.jobtracker;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StatusClassifierTest {
    private final StatusClassifier classifier = new StatusClassifier();

    @Test
    void classifiesRejected() {
        EmailRecord email = email("Application update", "Unfortunately, we are not moving forward.");

        assertEquals(Status.REJECTED, classifier.classify(email));
    }

    @Test
    void classifiesOffer() {
        EmailRecord email = email("Job offer", "We are pleased to offer you the role.");

        assertEquals(Status.OFFER, classifier.classify(email));
    }

    @Test
    void classifiesInterview() {
        EmailRecord email = email("Next round", "Please schedule a call for an interview.");

        assertEquals(Status.INTERVIEW, classifier.classify(email));
    }

    @Test
    void classifiesApplied() {
        EmailRecord email = email("Application received", "Thank you for applying.");

        assertEquals(Status.APPLIED, classifier.classify(email));
    }

    @Test
    void classifiesIndeedApplicationAsApplied() {
        EmailRecord email = new EmailRecord(
                "",
                "Indeed Apply",
                "indeedapply@indeed.com",
                "Indeed Application: SAP ABAP Trainee",
                "");

        assertEquals(Status.APPLIED, classifier.classify(email));
    }

    @Test
    void classifiesWorkdayThankYouApplicationAsApplied() {
        EmailRecord email = new EmailRecord(
                "",
                "",
                "gea@myworkday.com",
                "Thank You For Your Application",
                "");

        assertEquals(Status.APPLIED, classifier.classify(email));
    }

    @Test
    void classifiesDirectYourApplicationForPositionAsApplied() {
        EmailRecord email = new EmailRecord(
                "",
                "",
                "hr.recruitment@henkel.com",
                "Your application for the position Junior SAP consultant at Henkel",
                "");

        assertEquals(Status.APPLIED, classifier.classify(email));
    }

    @Test
    void classifiesOwnSentApplicationAsApplied() {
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

        assertEquals(Status.APPLIED, classifier.classify(email));
    }

    @Test
    void forcesIndeedMatchRecommendationsToOther() {
        EmailRecord email = new EmailRecord(
                "",
                "",
                "donotreply@match.indeed.com",
                "Developer - Application Development N 4A @ Genpact India Pvt. Ltd.",
                "");

        assertEquals(Status.OTHER, classifier.classify(email));
    }

    @Test
    void classifiesOther() {
        EmailRecord email = email("Newsletter", "Here are this week's updates.");

        assertEquals(Status.OTHER, classifier.classify(email));
    }

    private EmailRecord email(String subject, String snippet) {
        return new EmailRecord("", "", "", subject, snippet);
    }
}
