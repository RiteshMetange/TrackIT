package com.ritesh.jobtracker;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AllowedEmailsTest {
    @Test
    void parsesCommaSeparatedAddressesCaseInsensitively() {
        AllowedEmails allowed = new AllowedEmails(" Alice@example.com, ,BOB@Example.com ");

        assertTrue(allowed.allows("alice@example.com"));
        assertTrue(allowed.allows(" Bob@example.com "));
        assertFalse(allowed.allows("mallory@example.com"));
        assertEquals(2, allowed.values().size());
    }

    @Test
    void missingConfigurationAllowsAnyGoogleEmail() {
        assertTrue(new AllowedEmails("").allows("alice@example.com"));
        assertFalse(AllowedEmails.parse(null).contains("alice@example.com"));
    }
}
