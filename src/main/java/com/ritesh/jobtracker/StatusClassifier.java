package com.ritesh.jobtracker;

import java.util.List;
import java.util.Locale;

public class StatusClassifier {
    private static final List<String> REJECTED_KEYWORDS = List.of(
            "unfortunately",
            "not selected",
            "not moving forward",
            "regret to inform",
            "other candidates");
    private static final List<String> OFFER_KEYWORDS = List.of(
            "offer letter",
            "pleased to offer",
            "job offer");
    private static final List<String> INTERVIEW_KEYWORDS = List.of(
            "interview",
            "shortlisted",
            "assessment",
            "next round",
            "schedule a call");
    private static final List<String> APPLIED_KEYWORDS = List.of(
            "thank you for applying",
            "thank you for your application",
            "application received",
            "application success",
            "application submitted",
            "we received your application",
            "your application for",
            "we are excited to receive your application",
            "application has been received");

    public Status classify(EmailRecord email) {
        String subject = lower(email.subject());
        String sender = lower(email.senderName() + " " + email.senderEmail());
        String text = subject + " " + lower(email.snippet());

        if (isForcedOther(sender, subject)) {
            return Status.OTHER;
        }

        if (containsAny(text, REJECTED_KEYWORDS)) {
            return Status.REJECTED;
        }
        if (containsAny(text, OFFER_KEYWORDS)) {
            return Status.OFFER;
        }
        if (containsAny(text, INTERVIEW_KEYWORDS)) {
            return Status.INTERVIEW;
        }
        if (containsAny(text, APPLIED_KEYWORDS)
                || subject.startsWith("indeed application:")
                || isOwnSentApplication(email, subject)) {
            return Status.APPLIED;
        }
        return Status.OTHER;
    }

    private boolean isForcedOther(String sender, String subject) {
        return sender.contains("@match.indeed.com")
                || sender.contains("alert")
                || sender.contains("digest")
                || sender.contains("recommend")
                || subject.contains("alert")
                || subject.contains("digest")
                || subject.contains("recommend");
    }

    private boolean isOwnSentApplication(EmailRecord email, String subject) {
        String ownEmail = lower(email.ownEmail());
        String senderEmail = lower(email.senderEmail());
        return !ownEmail.isBlank()
                && senderEmail.equals(ownEmail)
                && (subject.startsWith("application for") || subject.startsWith("sap application"));
    }

    private boolean containsAny(String text, List<String> keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private String lower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }
}
