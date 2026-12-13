package com.ritesh.jobtracker;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CompanyRoleExtractor {
    private static final List<String> PURE_GENERIC_DISPLAY_NAMES = List.of(
            "careers",
            "jobs",
            "team",
            "talent acquisition",
            "recruitment",
            "recruiting",
            "hiring",
            "notifications",
            "talent",
            "support",
            "alerts",
            "social",
            "mail",
            "hr",
            "no-reply",
            "noreply",
            "computers",
            "workday",
            "greenhouse",
            "lever",
            "smartrecruiters",
            "icims",
            "taleo",
            "successfactors",
            "naukri",
            "linkedin");
    // Words that never identify a company on their own; a name made only of these (e.g. "HR Team") is generic.
    // Deliberately smaller than PURE_GENERIC_DISPLAY_NAMES so real names like "Team Computers" are kept.
    private static final Set<String> GENERIC_FILLER_WORDS = Set.of(
            "careers", "jobs", "team", "talent", "acquisition", "recruitment", "recruiting", "hiring",
            "notifications", "support", "alerts", "hr", "no-reply", "noreply");
    private static final List<String> KNOWN_JOB_WORDS = List.of(
            "developer",
            "engineer",
            "consultant",
            "analyst",
            "associate",
            "architect",
            "manager",
            "lead",
            "intern",
            "trainee",
            "specialist",
            "administrator");
    private static final List<String> ATS_DOMAINS = List.of(
            "myworkday.com",
            "workday.com",
            "greenhouse.io",
            "lever.co",
            "smartrecruiters.com",
            "icims.com",
            "taleo.net",
            "successfactors.com",
            "naukri.com",
            "linkedin.com");
    private static final List<String> DOMAIN_PREFIXES_TO_IGNORE = List.of(
            "careers",
            "mail",
            "jobs",
            "noreply",
            "no-reply",
            "notification",
            "notifications",
            "talent",
            "recruiting",
            "hr");
    private static final List<String> PERSONAL_EMAIL_DOMAINS = List.of(
            "gmail.com",
            "googlemail.com",
            "outlook.com",
            "hotmail.com",
            "live.com",
            "yahoo.com",
            "icloud.com",
            "aol.com",
            "proton.me",
            "protonmail.com");
    private static final Pattern PREFIX_AT_PATTERN = Pattern.compile(
            "(?i)^(?:Careers|Jobs|Talent Acquisition|Recruiting|Recruitment|Hiring|Notifications|HR|no-reply|noreply)\\s+(?:at|from)\\s+(.+)$");
    private static final Pattern SUFFIX_PATTERN = Pattern.compile(
            "(?i)^(.+?)\\s*[-:|]?\\s*(?:Careers|Talent Acquisition|Recruiting|Recruitment|Hiring|Notifications|Jobs|HR|no-reply|noreply)$");
    private static final Pattern DOMAIN_PATTERN = Pattern.compile("@(?:www\\.)?([^>\\s]+)");
    private static final Pattern EMAIL_LOCAL_PART_PATTERN = Pattern.compile("^([^@\\s]+)@");
    private static final Pattern DIRECT_POSITION_PATTERN = Pattern.compile(
            "(?i)\\bapplication\\s+for\\s+the\\s+position\\s+(.+?)\\s+at\\s+(.+)$");
    private static final Pattern TRAILING_CODE_PATTERN = Pattern.compile("\\s*\\([^)]*\\d[^)]*\\)\\s*$");
    private static final Pattern TRAILING_JOB_ID_PATTERN = Pattern.compile(
            "(?i)\\s*(?:[-|:]\\s*)?(?:Req(?:uisition)?\\s*(?:ID)?|Job\\s*(?:ID)?|Job\\s*Req\\s*(?:ID)?|ID)\\s*#?:?\\s*[A-Z0-9-]*\\d[A-Z0-9-]*\\s*$");
    private static final Pattern SENT_APPLICATION_PATTERN = Pattern.compile("(?i)^application\\s+for\\s+(.+)$");
    private static final Pattern SENT_SAP_PATTERN = Pattern.compile("(?i)^sap\\s+application\\s*[-:]?\\s*(.+)$");
    private static final Pattern PERSON_NAME_PATTERN = Pattern.compile("[A-Za-z]+(?:\\s+[A-Za-z]+){1,3}");
    private static final Pattern KNOWN_JOB_WORD_PATTERN = Pattern.compile(
            "\\b(?:" + String.join("|", KNOWN_JOB_WORDS) + ")\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern LOWER_LETTER_PATTERN = Pattern.compile("[a-z]");
    private static final Pattern LETTER_PATTERN = Pattern.compile("[A-Za-z]");
    private static final Set<String> SECOND_LEVEL_LABELS = Set.of("co", "com", "org", "net", "ac", "gov", "edu");
    private static final List<Pattern> ROLE_PATTERNS = List.of(
            Pattern.compile("(?i)\\b(?:application|applying|applied)\\s+for\\s+(.+)$"),
            Pattern.compile("(?i)\\byour\\s+application\\s+to\\s+(.+)$"),
            Pattern.compile("(?i)\\bapplication\\s*:\\s*(.+)$"),
            Pattern.compile("(?i)^(.+?)\\s+-\\s+application\\b"),
            Pattern.compile("(?i)^(?!(?:your\\s+)?application\\b)(.+?)\\s+at\\s+.+$"),
            Pattern.compile("(?i)\\bposition\\s+of\\s+(.+)$"),
            Pattern.compile("(?i)\\brole\\s+of\\s+(.+)$"));

    public CompanyRole extract(EmailRecord email) {
        return extract(email, Source.from(email));
    }

    public CompanyRole extract(EmailRecord email, Source source) {
        if (source == Source.INDEED) {
            return extractIndeed(email);
        }
        if (source == Source.WORKDAY) {
            return extractWorkday(email);
        }
        if (source == Source.SENT) {
            return extractSent(email);
        }
        return extractDirect(email);
    }

    private CompanyRole extractDirect(EmailRecord email) {
        CompanyRole directPattern = extractDirectPositionPattern(email.subject());
        if (directPattern != null) {
            return directPattern;
        }
        return new CompanyRole(
                extractCompany(email.senderName(), email.senderEmail()),
                extractRole(email.subject(), email.snippet()));
    }

    private CompanyRole extractIndeed(EmailRecord email) {
        String subject = normalizeSpaces(email.subject());
        String value = subject.replaceFirst("(?i)^indeed\\s+application\\s*:\\s*", "");
        String[] parts = value.split("\\s+@\\s+", 2);
        String role = cleanRole(parts[0]);
        String company = parts.length > 1 ? toCompanyCase(parts[1]) : "Unknown";
        if (company.equalsIgnoreCase("Indeed")) {
            company = "Unknown";
        }
        return new CompanyRole(company, isLikelyRole(role) ? role : "Unknown");
    }

    private CompanyRole extractWorkday(EmailRecord email) {
        return new CompanyRole(companyFromWorkdayEmail(email.senderEmail()), extractRole(email.subject(), email.snippet()));
    }

    private CompanyRole extractSent(EmailRecord email) {
        return new CompanyRole(companyFromRecipient(email.toName(), email.toEmail()), roleFromSentSubject(email));
    }

    public String extractCompany(String senderName, String senderEmail) {
        String company = cleanCompanyName(senderName);
        if (!isGenericCompanyName(company)) {
            return toCompanyCase(company);
        }
        return companyFromEmail(senderEmail);
    }

    public String extractRole(String subject) {
        return extractRole(subject, "");
    }

    public String extractRole(String subject, String snippet) {
        String role = extractRoleFromText(subject, false);
        if (isLikelyRole(role)) {
            return cleanRole(role);
        }

        role = extractRoleFromText(snippet, true);
        if (isLikelySnippetRole(role)) {
            return cleanRole(role) + " (?)";
        }

        return "Unknown";
    }

    private CompanyRole extractDirectPositionPattern(String subject) {
        Matcher matcher = DIRECT_POSITION_PATTERN.matcher(normalizeSpaces(subject));
        if (!matcher.find()) {
            return null;
        }

        String role = cleanRole(matcher.group(1));
        String company = stripOuterSeparators(matcher.group(2));
        if (!isLikelyRole(role) || isGenericCompanyName(company)) {
            return null;
        }

        return new CompanyRole(toCompanyCase(company), role);
    }

    private String cleanCompanyName(String senderName) {
        String cleaned = normalizeSpaces(nullToEmpty(senderName).replace('"', ' '));
        Matcher prefixMatcher = PREFIX_AT_PATTERN.matcher(cleaned);
        if (prefixMatcher.matches()) {
            return stripAfterGenericRemoval(prefixMatcher.group(1));
        }

        Matcher suffixMatcher = SUFFIX_PATTERN.matcher(cleaned);
        if (suffixMatcher.matches()) {
            return stripAfterGenericRemoval(suffixMatcher.group(1));
        }

        return stripOuterSeparators(cleaned);
    }

    private String stripAfterGenericRemoval(String value) {
        String cleaned = normalizeSpaces(value);
        cleaned = cleaned.replaceAll("(?i)^(?:at|from|the|team|[-:|])+\\s*", "");
        cleaned = cleaned.replaceAll("(?i)\\s*(?:at|from|the|team|[-:|])+$", "");
        return stripOuterSeparators(cleaned);
    }

    private String stripOuterSeparators(String value) {
        String cleaned = normalizeSpaces(value);
        cleaned = cleaned.replaceAll("^\\s*[-:|]+\\s*", "");
        cleaned = cleaned.replaceAll("\\s*[-:|]+\\s*$", "");
        return normalizeSpaces(cleaned);
    }

    private boolean isGenericCompanyName(String company) {
        String cleaned = normalizeSpaces(company);
        String lower = cleaned.toLowerCase(Locale.ROOT);
        return lower.isBlank()
                || PURE_GENERIC_DISPLAY_NAMES.contains(lower)
                || !LOWER_LETTER_PATTERN.matcher(lower).find()
                || consistsOnlyOfGenericWords(lower);
    }

    private boolean consistsOnlyOfGenericWords(String lower) {
        for (String word : lower.split("[\\s_]+")) {
            if (!word.isBlank() && !GENERIC_FILLER_WORDS.contains(word)) {
                return false;
            }
        }
        return true;
    }

    private String companyFromEmail(String senderEmail) {
        String domain = extractDomain(senderEmail);
        if (isKnownAtsDomain(domain)) {
            String localPartCompany = companyFromEmailLocalPart(senderEmail);
            if (!isGenericCompanyName(localPartCompany)) {
                return toCompanyCase(localPartCompany);
            }
            return "Unknown";
        }

        String label = registrableLabel(domain);
        return label.isBlank() ? "Unknown" : toCompanyCase(label);
    }

    private String registrableLabel(String domain) {
        List<String> labels = new ArrayList<>();
        for (String part : domain.split("\\.")) {
            if (!part.isBlank()) {
                labels.add(part.toLowerCase(Locale.ROOT));
            }
        }
        if (labels.size() > 1) {
            labels.removeLast();
        }
        if (labels.size() > 1 && SECOND_LEVEL_LABELS.contains(labels.getLast())) {
            labels.removeLast();
        }
        for (int i = labels.size() - 1; i >= 0; i--) {
            if (!DOMAIN_PREFIXES_TO_IGNORE.contains(labels.get(i))) {
                return labels.get(i);
            }
        }
        return "";
    }

    private String companyFromWorkdayEmail(String senderEmail) {
        String email = nullToEmpty(senderEmail).toLowerCase(Locale.ROOT);
        int suffix = email.indexOf("@myworkday.com");
        if (suffix <= 0) {
            return "Unknown";
        }

        String company = email.substring(0, suffix).replaceAll("[._-]+", " ");
        company = normalizeSpaces(company);
        if (company.length() <= 4) {
            return company.toUpperCase(Locale.ROOT);
        }
        return toCompanyCase(company);
    }

    private String companyFromRecipient(String toName, String toEmail) {
        String company = stripOuterSeparators(toName);
        if (!isGenericCompanyName(company)) {
            return toCompanyCase(company);
        }

        String domain = extractDomain(toEmail);
        if (PERSONAL_EMAIL_DOMAINS.contains(domain)) {
            return "Unknown";
        }
        return companyFromEmail(toEmail);
    }

    private String extractDomain(String senderEmail) {
        Matcher matcher = DOMAIN_PATTERN.matcher(nullToEmpty(senderEmail));
        String domain = matcher.find() ? matcher.group(1) : senderEmail;
        return nullToEmpty(domain).toLowerCase(Locale.ROOT);
    }

    private boolean isKnownAtsDomain(String domain) {
        String lower = nullToEmpty(domain).toLowerCase(Locale.ROOT);
        for (String atsDomain : ATS_DOMAINS) {
            if (lower.equals(atsDomain) || lower.endsWith("." + atsDomain)) {
                return true;
            }
        }
        return false;
    }

    private String companyFromEmailLocalPart(String senderEmail) {
        Matcher matcher = EMAIL_LOCAL_PART_PATTERN.matcher(nullToEmpty(senderEmail));
        if (!matcher.find()) {
            return "";
        }
        String localPart = matcher.group(1);
        localPart = localPart.replaceAll("(?i)^(?:no-reply|noreply|careers|jobs|mail|hr)[._-]+", "");
        localPart = localPart.replaceAll("(?i)[._-]+(?:no-reply|noreply|careers|jobs|mail|hr)$", "");
        return localPart.replaceAll("[._-]+", " ");
    }

    private String roleFromSentSubject(EmailRecord email) {
        String subject = normalizeSpaces(email.subject());
        String role = "";
        Matcher applicationMatcher = SENT_APPLICATION_PATTERN.matcher(subject);
        if (applicationMatcher.find()) {
            role = applicationMatcher.group(1);
        } else {
            Matcher sapMatcher = SENT_SAP_PATTERN.matcher(subject);
            if (sapMatcher.find()) {
                role = sapMatcher.group(1);
            }
        }

        role = removeSentNameSuffix(role, email.ownDisplayName());
        role = cleanRole(role);
        return isLikelyRole(role) ? role : "Unknown";
    }

    private String removeSentNameSuffix(String role, String ownDisplayName) {
        String cleaned = normalizeSpaces(role);
        int separator = cleaned.lastIndexOf(" - ");
        if (separator < 0) {
            return cleaned;
        }

        String suffix = cleaned.substring(separator + 3).trim();
        if (looksLikePersonName(suffix) || suffix.equalsIgnoreCase(normalizeSpaces(ownDisplayName))) {
            return cleaned.substring(0, separator).trim();
        }
        return cleaned;
    }

    private boolean looksLikePersonName(String value) {
        String cleaned = normalizeSpaces(value);
        return PERSON_NAME_PATTERN.matcher(cleaned).matches() && !containsKnownJobWord(cleaned);
    }

    private String extractRoleFromText(String text, boolean fromSnippet) {
        String normalized = normalizeSpaces(text);
        for (Pattern pattern : ROLE_PATTERNS) {
            Matcher matcher = pattern.matcher(normalized);
            if (matcher.find()) {
                String role = cleanRole(matcher.group(1));
                if (fromSnippet ? isLikelySnippetRole(role) : isLikelyRole(role)) {
                    return role;
                }
            }
        }

        String role = roleAfterLastDelimiter(normalized, ':');
        if (fromSnippet ? isLikelySnippetRole(role) : isLikelyRole(role)) {
            return cleanRole(role);
        }

        role = roleAfterLastDelimiter(normalized, '-');
        if (fromSnippet ? isLikelySnippetRole(role) : isLikelyRole(role)) {
            return cleanRole(role);
        }

        return "";
    }

    private String roleAfterLastDelimiter(String subject, char delimiter) {
        int index = subject.lastIndexOf(delimiter);
        if (index < 0 || index + 1 >= subject.length()) {
            return "";
        }
        return subject.substring(index + 1);
    }

    // These heuristics are deliberately small and visible so bad cases are easy to tune.
    private boolean isLikelyRole(String value) {
        String cleaned = cleanRole(value);
        String lower = cleaned.toLowerCase(Locale.ROOT);
        return cleaned.length() >= 3
                && cleaned.length() <= 100
                && LETTER_PATTERN.matcher(cleaned).find()
                && !lower.equals("applying")
                && !lower.startsWith("applying ")
                && !lower.equals("application received")
                && !lower.equals("application success")
                && !lower.equals("thank you for applying")
                && !lower.equals("application status");
    }

    private boolean isLikelySnippetRole(String value) {
        String cleaned = cleanRole(value);
        if (!isLikelyRole(cleaned)) {
            return false;
        }
        return wordCount(cleaned) >= 3 || containsKnownJobWord(cleaned);
    }

    private String cleanRole(String value) {
        String role = normalizeSpaces(nullToEmpty(value));
        role = role.replaceFirst("(?i)^(?:the\\s+)?(?:position|role|post)\\s+of\\s+", "");
        role = TRAILING_CODE_PATTERN.matcher(role).replaceAll("");
        role = TRAILING_JOB_ID_PATTERN.matcher(role).replaceAll("");
        role = role.split("(?i)\\s+at\\s+", 2)[0];
        role = role.split("\\|", 2)[0];
        role = role.replaceAll("(?i)\\s+-\\s+(?:req(?:uisition)?|job|id)\\b.*$", "");
        role = role.replaceAll("\\s*[,;]+\\s*$", "");

        String[] commaParts = role.split("\\s*,\\s*");
        if (commaParts.length > 1 && commaParts[0].length() >= 3) {
            role = commaParts[0];
        }
        return normalizeSpaces(role);
    }

    private int wordCount(String value) {
        String cleaned = normalizeSpaces(value);
        if (cleaned.isBlank()) {
            return 0;
        }
        return cleaned.split("\\s+").length;
    }

    private boolean containsKnownJobWord(String value) {
        return KNOWN_JOB_WORD_PATTERN.matcher(normalizeSpaces(value)).find();
    }

    private String normalizeSpaces(String value) {
        return nullToEmpty(value).replaceAll("\\s+", " ").trim();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private String toCompanyCase(String value) {
        String cleaned = normalizeSpaces(nullToEmpty(value).replace('-', ' '));
        String[] words = cleaned.split(" ");
        StringBuilder title = new StringBuilder();
        for (String word : words) {
            if (word.isBlank()) {
                continue;
            }
            if (!title.isEmpty()) {
                title.append(' ');
            }
            title.append(formatCompanyWord(word));
        }
        return title.isEmpty() ? "Unknown" : title.toString();
    }

    private String formatCompanyWord(String word) {
        String lettersOnly = word.replaceAll("[^A-Za-z]", "");
        if (lettersOnly.length() > 1 && lettersOnly.length() <= 5
                && lettersOnly.equals(lettersOnly.toUpperCase(Locale.ROOT))) {
            return word;
        }
        return Character.toUpperCase(word.charAt(0)) + word.substring(1).toLowerCase(Locale.ROOT);
    }

    public record CompanyRole(String company, String role) {

    }
}