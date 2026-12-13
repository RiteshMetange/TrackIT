package com.ritesh.jobtracker;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SourceDetectorTest {
    @Test void detectsRequestedExamplesAndSuffixSubdomains() {
        assertEquals(Source.LINKEDIN, SourceDetector.detect("jobs@linkedin.com", "me@example.com"));
        assertEquals(Source.INDEED, SourceDetector.detect("alerts@indeed.com", "me@example.com"));
        assertEquals(Source.NAUKRI, SourceDetector.detect("jobs@naukri.com", "me@example.com"));
        assertEquals(Source.WORKDAY, SourceDetector.detect("jobs@acme.myworkday.com", "me@example.com"));
        assertEquals(Source.WORKDAY, SourceDetector.detect("jobs@careers.workday.com", "me@example.com"));
        assertEquals(Source.LINKEDIN, SourceDetector.detect("jobs@eu.linkedin.com", "me@example.com"));
        assertEquals(Source.COMPANY, SourceDetector.detect("jobs@company.example", "me@example.com"));
    }

    @Test void ownAddressTakesPrecedence() {
        assertEquals(Source.SENT, SourceDetector.detect("My Name <me@example.com>", "me@example.com"));
    }

    @Test void recognizesAllConfiguredDomains() {
        assertEquals(Source.FOUNDIT, SourceDetector.detect("jobs@monsterindia.com", ""));
        assertEquals(Source.FOUNDIT, SourceDetector.detect("jobs@foundit.in", ""));
        assertEquals(Source.SHINE, SourceDetector.detect("jobs@shine.com", ""));
        assertEquals(Source.INTERNSHALA, SourceDetector.detect("jobs@internshala.com", ""));
        assertEquals(Source.UNSTOP, SourceDetector.detect("jobs@unstop.com", ""));
        assertEquals(Source.GLASSDOOR, SourceDetector.detect("jobs@glassdoor.com", ""));
        assertEquals(Source.WELLFOUND, SourceDetector.detect("jobs@angel.co", ""));
        assertEquals(Source.CUTSHORT, SourceDetector.detect("jobs@cutshort.io", ""));
        assertEquals(Source.INSTAHYRE, SourceDetector.detect("jobs@instahyre.com", ""));
        assertEquals(Source.SMARTRECRUITERS, SourceDetector.detect("jobs@smartrecruiters.com", ""));
        assertEquals(Source.GREENHOUSE, SourceDetector.detect("jobs@greenhouse-mail.io", ""));
        assertEquals(Source.LEVER, SourceDetector.detect("jobs@lever.co", ""));
        assertEquals(Source.ICIMS, SourceDetector.detect("jobs@icims.com", ""));
        assertEquals(Source.TALEO, SourceDetector.detect("jobs@taleo.net", ""));
        assertEquals(Source.SUCCESSFACTORS, SourceDetector.detect("jobs@eu.successfactors.eu", ""));
        assertEquals(Source.JOBVITE, SourceDetector.detect("jobs@jobvite.com", ""));
        assertEquals(Source.ASHBY, SourceDetector.detect("jobs@ashbyhq.com", ""));
    }
}
