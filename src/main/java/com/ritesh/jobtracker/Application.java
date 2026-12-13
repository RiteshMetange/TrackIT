package com.ritesh.jobtracker;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;

public record Application(
        int id,
        String gmailMessageId,
        LocalDate appliedDate,
        String company,
        String role,
        Status status,
        String source,
        String sender,
        String subject,
        String notes,
        boolean userEdited,
        String jobUrl) {

    public Application(int id, String gmailMessageId, LocalDate appliedDate, String company, String role,
            Status status, String source, String sender, String subject, String notes, boolean userEdited) {
        this(id, gmailMessageId, appliedDate, company, role, status, source, sender, subject, notes, userEdited, "");
    }

    /** Normalises text fields so the rest of the app never has to null-check them. */
    public Application {
        Objects.requireNonNull(appliedDate, "appliedDate must not be null");
        Objects.requireNonNull(status, "status must not be null");
        gmailMessageId = nullToEmpty(gmailMessageId);
        company = nullToEmpty(company);
        role = nullToEmpty(role);
        source = nullToEmpty(source);
        sender = nullToEmpty(sender);
        subject = nullToEmpty(subject);
        notes = nullToEmpty(notes);
        jobUrl = nullToEmpty(jobUrl);
    }

    public Application withField(String field, String value) {
        String text = nullToEmpty(value).trim();
        return switch (field.trim().toLowerCase(Locale.ROOT)) {
            case "company" -> edited(requireNotBlank("company", text), role, status, notes);
            case "role" -> edited(company, requireNotBlank("role", text), status, notes);
            case "status" -> edited(company, role, parseStatus(text), notes);
            case "notes" -> edited(company, role, status, text);
            case "joburl" -> edited(company, role, status, notes, text);
            default -> throw new IllegalArgumentException("Editable fields are company, role, status, notes, and job link.");
        };
    }

    private Application edited(String newCompany, String newRole, Status newStatus, String newNotes) {
        return edited(newCompany, newRole, newStatus, newNotes, jobUrl);
    }

    private Application edited(String newCompany, String newRole, Status newStatus, String newNotes, String newJobUrl) {
        return new Application(id, gmailMessageId, appliedDate, newCompany, newRole, newStatus,
                source, sender, subject, newNotes, true, newJobUrl);
    }

    private static Status parseStatus(String value) {
        try {
            return Status.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Status must be one of: " + Arrays.toString(Status.values()) + ".");
        }
    }

    private static String requireNotBlank(String field, String value) {
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be empty.");
        }
        return value;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
