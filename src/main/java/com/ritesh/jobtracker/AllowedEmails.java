package com.ritesh.jobtracker;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public final class AllowedEmails {
    private final Set<String> values;

    public AllowedEmails(String configuredEmails) {
        this.values = parse(configuredEmails);
    }

    public static Set<String> parse(String configuredEmails) {
        if (configuredEmails == null || configuredEmails.isBlank()) return Set.of();
        return Arrays.stream(configuredEmails.split(","))
                .map(email -> email.trim())
                .filter(email -> !email.isEmpty())
                .map(email -> email.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean allows(String email) {
        return values.isEmpty() || (email != null && values.contains(email.trim().toLowerCase(Locale.ROOT)));
    }

    public Set<String> values() { return values; }
}
