package com.ritesh.jobtracker;

public record EmailRecord(
        String date,
        String senderName,
        String senderEmail,
        String toName,
        String toEmail,
        String subject,
        String snippet,
        String ownEmail,
        String ownDisplayName) {

    public EmailRecord(String date, String senderName, String senderEmail, String subject, String snippet) {
        this(date, senderName, senderEmail, "", "", subject, snippet, "", "");
    }
}
