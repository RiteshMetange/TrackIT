package com.ritesh.jobtracker;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SourceDetector {
    private static final Pattern ANGLE_ADDRESS = Pattern.compile("<\\s*([^>]+)\\s*>");
    private static final Pattern EMAIL_ADDRESS = Pattern.compile("[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", Pattern.CASE_INSENSITIVE);
    private static final Map<Source, String[]> DOMAINS = domains();

    private SourceDetector() {}

    public static Source detect(String sender, String ownEmail) {
        String senderAddress = address(sender);
        String ownAddress = address(ownEmail);
        if (!ownAddress.isEmpty() && senderAddress.equals(ownAddress)) return Source.SENT;
        String domain = domain(senderAddress);
        for (Map.Entry<Source, String[]> entry : DOMAINS.entrySet()) {
            for (String suffix : entry.getValue()) {
                if (domain.equals(suffix) || domain.endsWith("." + suffix)) return entry.getKey();
            }
        }
        return Source.COMPANY;
    }

    public static String displayName(String source) {
        if (source == null || source.isBlank()) return "Other";
        try {
            return displayName(Source.valueOf(source.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return "Other";
        }
    }

    public static String displayName(Source source) {
        return switch (source) {
            case LINKEDIN -> "LinkedIn";
            case INDEED -> "Indeed";
            case NAUKRI -> "Naukri";
            case FOUNDIT -> "Foundit";
            case SHINE -> "Shine";
            case INTERNSHALA -> "Internshala";
            case UNSTOP -> "Unstop";
            case GLASSDOOR -> "Glassdoor";
            case WELLFOUND -> "Wellfound";
            case CUTSHORT -> "Cutshort";
            case INSTAHYRE -> "Instahyre";
            case WORKDAY -> "Workday";
            case SMARTRECRUITERS -> "SmartRecruiters";
            case GREENHOUSE -> "Greenhouse";
            case LEVER -> "Lever";
            case ICIMS -> "iCIMS";
            case TALEO -> "Taleo";
            case SUCCESSFACTORS -> "SuccessFactors";
            case JOBVITE -> "Jobvite";
            case ASHBY -> "Ashby";
            case COMPANY -> "Company";
            case SENT -> "Sent by me";
            case MANUAL -> "Manual";
            case OTHER -> "Other";
            case DIRECT -> "Other";
        };
    }

    public static String canonicalName(String source) {
        if (source == null || source.isBlank()) return Source.OTHER.name();
        String normalized=source.trim().toUpperCase(Locale.ROOT);
        if ("DIRECT".equals(normalized)) return Source.OTHER.name();
        try { return Source.valueOf(normalized).name(); }
        catch (IllegalArgumentException e) { return Source.OTHER.name(); }
    }

    private static String address(String value) {
        if (value == null) return "";
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        Matcher angle = ANGLE_ADDRESS.matcher(trimmed);
        if (angle.find()) trimmed = angle.group(1).trim();
        else {
            Matcher email = EMAIL_ADDRESS.matcher(trimmed);
            if (email.find()) trimmed = email.group();
        }
        return trimmed;
    }

    private static String domain(String email) {
        int at = email.lastIndexOf('@');
        return at >= 0 && at < email.length() - 1 ? email.substring(at + 1) : "";
    }

    private static Map<Source, String[]> domains() {
        Map<Source, String[]> map = new LinkedHashMap<>();
        map.put(Source.LINKEDIN, new String[]{"linkedin.com"});
        map.put(Source.INDEED, new String[]{"indeed.com"});
        map.put(Source.NAUKRI, new String[]{"naukri.com"});
        map.put(Source.FOUNDIT, new String[]{"foundit.in", "monsterindia.com"});
        map.put(Source.SHINE, new String[]{"shine.com"});
        map.put(Source.INTERNSHALA, new String[]{"internshala.com"});
        map.put(Source.UNSTOP, new String[]{"unstop.com"});
        map.put(Source.GLASSDOOR, new String[]{"glassdoor.com"});
        map.put(Source.WELLFOUND, new String[]{"wellfound.com", "angel.co"});
        map.put(Source.CUTSHORT, new String[]{"cutshort.io"});
        map.put(Source.INSTAHYRE, new String[]{"instahyre.com"});
        map.put(Source.WORKDAY, new String[]{"myworkday.com", "workday.com"});
        map.put(Source.SMARTRECRUITERS, new String[]{"smartrecruiters.com"});
        map.put(Source.GREENHOUSE, new String[]{"greenhouse.io", "greenhouse-mail.io"});
        map.put(Source.LEVER, new String[]{"lever.co"});
        map.put(Source.ICIMS, new String[]{"icims.com"});
        map.put(Source.TALEO, new String[]{"taleo.net"});
        map.put(Source.SUCCESSFACTORS, new String[]{"successfactors.com", "successfactors.eu"});
        map.put(Source.JOBVITE, new String[]{"jobvite.com"});
        map.put(Source.ASHBY, new String[]{"ashbyhq.com"});
        return Map.copyOf(map);
    }
}
