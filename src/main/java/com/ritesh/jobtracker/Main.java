package com.ritesh.jobtracker;

import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.HttpTransport;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.util.store.FileDataStoreFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.GmailScopes;
import com.google.api.services.gmail.model.ListMessagesResponse;
import com.google.api.services.gmail.model.Message;
import com.google.api.services.gmail.model.MessagePartHeader;
import com.google.api.services.gmail.model.Profile;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Main {
    private static final String APPLICATION_NAME = "TrackIT";
    private static final JsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();
    private static final String CREDENTIALS_FILE = "/credentials.json";
    private static final String TOKENS_DIRECTORY = System.getProperty("user.home") + "\\.trackit-tokens";
    private static final String USER_ID = "me";
    private static final String QUERY = "subject:(application OR \"thank you for applying\" OR \"application received\" "
            + "OR \"application success\" OR \"application status\" OR interview OR shortlisted OR \"next steps\" "
            + "OR unfortunately OR \"not selected\" OR \"job offer\" OR \"offer letter\" OR \"we received your application\") "
            + "-category:promotions -category:social newer_than:365d in:anywhere";
    private static final List<String> METADATA_HEADERS = List.of("Subject", "From", "To", "Date");
    private static final Pattern FROM_HEADER_PATTERN = Pattern.compile("^(.*?)\\s*<([^>]+)>$");
    private static final DateTimeFormatter DISPLAY_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final List<DateTimeFormatter> EMAIL_DATE_FORMATTERS = List.of(
            DateTimeFormatter.RFC_1123_DATE_TIME,
            emailDateFormatter("EEE, d MMM yyyy HH:mm:ss Z"),
            emailDateFormatter("d MMM yyyy HH:mm:ss Z"),
            emailDateFormatter("EEE, d MMM yyyy HH:mm Z"),
            emailDateFormatter("d MMM yyyy HH:mm Z"),
            emailDateFormatter("EEE, d MMM yyyy HH:mm:ss z"),
            emailDateFormatter("d MMM yyyy HH:mm:ss z"));

    public static void main(String[] args) {
        try {
            System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
            List<String> command = parseCommandArguments(args);
            if (command.isEmpty()) { printHelp(); return; }
            runCommand(command);
        } catch (ApplicationCsvStore.CsvAccessException | ApplicationCsvStore.InvalidCsvException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        } catch (IOException | GeneralSecurityException e) {
            System.err.println("Gmail/network operation failed: " + e.getMessage());
            System.exit(1);
        } catch (RuntimeException e) {
            System.err.println("TrackIT failed: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void runCommand(List<String> args) throws IOException, GeneralSecurityException {
        String command = args.getFirst().toLowerCase(Locale.ROOT);
        ApplicationCsvStore store = new ApplicationCsvStore(Path.of("applications.csv"));
        switch (command) {
            case "sync" -> {
                requireCount(args, 1, "Usage: sync");
                HttpTransport transport = GoogleNetHttpTransport.newTrustedTransport();
                Gmail gmail = new Gmail.Builder(transport, JSON_FACTORY, authorize(transport)).setApplicationName(APPLICATION_NAME).build();
                List<TrackedEmail> fetched = fetchMatchingMessages(gmail);
                List<Application> incoming = new ArrayList<>();
                for (TrackedEmail item : fetched) {
                    LocalDate date = applicationDate(item);
                    incoming.add(new Application(0, item.messageId(), date, item.company(), item.role(), item.status(),
                            item.source().name(), item.rawSender(), item.rawSubject(), "", false));
                }
                ApplicationCsvStore.SyncResult result = store.sync(incoming);
                System.out.printf("Added %d new, %d already saved.%n", result.added(), result.alreadySaved());
            }
            case "list" -> listCommand(args, store);
            case "edit" -> editCommand(args, store);
            case "add" -> addCommand(args, store);
            case "delete" -> deleteCommand(args, store);
            case "summary" -> summaryCommand(args, store);
            case "dashboard" -> dashboardCommand(args, store);
            default -> printHelp();
        }
    }

    private static void dashboardCommand(List<String> args, ApplicationCsvStore store) throws IOException {
        requireCount(args, 1, "Usage: dashboard");
        Path dashboard = Path.of("dashboard.html").toAbsolutePath();
        DashboardGenerator.write(store.loadLenient(), LocalDateTime.now(), dashboard);
        if (DashboardGenerator.openInBrowser(dashboard)) {
            System.out.println("Opened dashboard: " + dashboard);
        } else {
            System.out.println("Dashboard saved to: " + dashboard);
        }
    }

    private static void listCommand(List<String> args, ApplicationCsvStore store) throws IOException {
        if (args.size() > 2) throw new IllegalArgumentException("Usage: list [status=APPLIED|INTERVIEW|REJECTED|OFFER|OTHER]");
        Status filter = args.size() == 2 ? statusFilter(args.get(1)) : null;
        Comparator<Application> newestFirst = Comparator
                .comparing((Application app) -> app.appliedDate())
                .reversed()
                .thenComparing(Comparator.comparingInt((Application app) -> app.id()).reversed());
        List<Application> apps = store.load().stream()
                .filter(app -> filter == null || app.status() == filter)
                .sorted(newestFirst)
                .toList();
        System.out.println("id | date | company | role | status | source | notes");
        for (Application app : apps) System.out.printf("%d | %s | %s | %s | %s | %s | %s%n", app.id(), app.appliedDate(),
                app.company(), app.role(), app.status(), app.source(), app.notes());
    }

    private static void editCommand(List<String> args, ApplicationCsvStore store) throws IOException {
        if (args.size() < 3) throw new IllegalArgumentException("Usage: edit <id> field=value [field=value ...]");
        int id = parseId(args.get(1));
        List<Application> apps = store.load();
        int index = findIndex(apps, id);
        Application edited = apps.get(index);
        for (int i = 2; i < args.size(); i++) {
            FieldValue pair = fieldValue(args.get(i));
            if (pair.field().equalsIgnoreCase("status")) validateStatus(pair.value());
            edited = edited.withField(pair.field(), pair.value());
        }
        apps.set(index, edited);
        store.write(apps);
        System.out.println("Updated application " + id + ".");
    }

    private static void addCommand(List<String> args, ApplicationCsvStore store) throws IOException {
        if (args.size() < 2) throw new IllegalArgumentException("Usage: add company=\"Company\" role=\"Role\" status=APPLIED [date=yyyy-MM-dd]");
        Map<String, String> values = fields(args, 1);
        for (String required : List.of("company", "role", "status"))
            if (!values.containsKey(required) || values.get(required).isBlank()) throw new IllegalArgumentException("Missing required field: " + required);
        LocalDate date;
        try { date = LocalDate.parse(values.getOrDefault("date", LocalDate.now().toString())); }
        catch (RuntimeException e) { throw new IllegalArgumentException("Date must use yyyy-MM-dd."); }
        Status status = parseStatus(values.get("status"));
        Application added = store.addManual(values.get("company"), values.get("role"), status, date, values.getOrDefault("notes", ""));
        System.out.println("Added application " + added.id() + ".");
    }

    private static void deleteCommand(List<String> args, ApplicationCsvStore store) throws IOException {
        requireCount(args, 2, "Usage: delete <id>");
        int id = parseId(args.get(1));
        store.delete(id);
        System.out.println("Deleted application " + id + ".");
    }

    private static void summaryCommand(List<String> args, ApplicationCsvStore store) throws IOException {
        requireCount(args, 1, "Usage: summary");
        List<Application> apps = store.load();
        for (Status status : List.of(Status.APPLIED, Status.INTERVIEW, Status.REJECTED, Status.OFFER, Status.OTHER))
            System.out.printf("%s: %d%n", status, apps.stream().filter(app -> app.status() == status).count());
        System.out.println("Total: " + apps.size());
    }

    private static Map<String, String> fields(List<String> args, int start) {
        Map<String, String> values = new java.util.LinkedHashMap<>();
        for (int i = start; i < args.size(); i++) {
            FieldValue item = fieldValue(args.get(i));
            String key = item.field().toLowerCase(Locale.ROOT);
            if (!Set.of("company", "role", "status", "date", "notes").contains(key)) throw new IllegalArgumentException("Unknown field: " + key);
            values.put(key, item.value());
        }
        return values;
    }

    private static FieldValue fieldValue(String raw) {
        int equals = raw.indexOf('=');
        if (equals < 1) throw new IllegalArgumentException("Expected field=value, got: " + raw);
        String value = raw.substring(equals + 1);
        if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) value = value.substring(1, value.length() - 1);
        return new FieldValue(raw.substring(0, equals).trim(), value);
    }

    private static Status statusFilter(String value) {
        FieldValue pair = fieldValue(value);
        if (!pair.field().equalsIgnoreCase("status")) throw new IllegalArgumentException("Only status=... is supported as a list filter.");
        return parseStatus(pair.value());
    }

    private static Status parseStatus(String value) {
        validateStatus(value);
        return Status.valueOf(value.trim().toUpperCase(Locale.ROOT));
    }

    private static void validateStatus(String value) {
        try { parseStatusWithoutValidation(value); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("Bad status '" + value + "'. Use APPLIED, INTERVIEW, REJECTED, OFFER, or OTHER."); }
    }

    private static Status parseStatusWithoutValidation(String value) { return Status.valueOf(value.trim().toUpperCase(Locale.ROOT)); }

    private static int parseId(String value) {
        try {
            int id = Integer.parseInt(value);
            if (id > 0) return id;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid id: " + value, e);
        }
        throw new IllegalArgumentException("Invalid id: " + value);
    }

    private static int findIndex(List<Application> apps, int id) {
        for (int i = 0; i < apps.size(); i++) if (apps.get(i).id() == id) return i;
        throw new IllegalArgumentException("No application with id " + id + ".");
    }

    private static void requireCount(List<String> args, int count, String usage) {
        if (args.size() != count) throw new IllegalArgumentException(usage);
    }

    private static void printHelp() {
        System.out.println("TrackIT commands: sync | list [status=STATUS] | edit <id> field=value... | add company=... role=... status=... [date=yyyy-MM-dd] | delete <id> | summary | dashboard");
    }

    private static List<String> tokenize(String input) {
        List<String> tokens = new ArrayList<>();
        StringBuilder token = new StringBuilder();
        char quote = 0;
        boolean slashQuoted = false; // quote was opened as \" (cmd style), so \" closes it too
        boolean active = false;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            char next = i + 1 < input.length() ? input.charAt(i + 1) : 0;
            boolean canStartQuote = !active || token.length() == 0 || token.charAt(token.length() - 1) == '=';
            if (c == '\\' && (next == '"' || next == '\'')) {
                if (quote == 0 && canStartQuote) { quote = next; slashQuoted = true; active = true; i++; continue; }
                if (quote == next && slashQuoted) { quote = 0; slashQuoted = false; i++; continue; }
            }
            if (c == '\\' && quote != 0 && i + 1 < input.length()) { token.append(next); active = true; i++; continue; }
            if ((c == '"' || c == '\'') && (quote == c || (quote == 0 && canStartQuote))) {
                quote = quote == 0 ? c : 0;
                slashQuoted = false;
                active = true;
                continue;
            }
            if (Character.isWhitespace(c) && quote == 0) {
                if (active) { tokens.add(token.toString()); token.setLength(0); active = false; }
            } else { token.append(c); active = true; }
        }
        if (quote != 0) throw new IllegalArgumentException("Unclosed quote in command arguments.");
        if (active) tokens.add(token.toString());
        return tokens;
    }

    static List<String> parseCommandArguments(String[] args) {
        if (args.length == 0) return List.of();
        if (args.length == 1) return tokenize(args[0]);
        String joined = String.join(" ", args);
        if (joined.indexOf('"') >= 0 || joined.indexOf('\'') >= 0) return tokenize(joined);
        return List.of(args);
    }

    private static Credential authorize(HttpTransport httpTransport) throws IOException {
        // OAuth client credentials must be copied into src/main/resources/credentials.json.
        InputStream credentialsStream = Main.class.getResourceAsStream(CREDENTIALS_FILE);
        if (credentialsStream == null) {
            throw new FileNotFoundException("Missing src/main/resources/credentials.json");
        }

        GoogleClientSecrets clientSecrets;
        try (InputStreamReader reader = new InputStreamReader(credentialsStream, StandardCharsets.UTF_8)) {
            clientSecrets = GoogleClientSecrets.load(JSON_FACTORY, reader);
        }

        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
                httpTransport,
                JSON_FACTORY,
                clientSecrets,
                List.of(GmailScopes.GMAIL_READONLY))
                // Tokens stay local to the project and are ignored by Git.
                .setDataStoreFactory(new FileDataStoreFactory(new File(TOKENS_DIRECTORY)))
                .setAccessType("offline")
                .build();

        LocalServerReceiver receiver = new LocalServerReceiver.Builder().setPort(8888).build();
        return new AuthorizationCodeInstalledApp(flow, receiver).authorize("user");
    }

    static List<TrackedEmail> fetchMatchingMessages(Gmail gmail) throws IOException {
        List<Message> messages = new ArrayList<>();
        String pageToken = null;
        do {
            ListMessagesResponse response = gmail.users().messages().list(USER_ID).setQ(QUERY)
                    .setMaxResults(100L).setPageToken(pageToken).execute();
            if (response.getMessages() != null) messages.addAll(response.getMessages());
            pageToken = response.getNextPageToken();
        } while (pageToken != null && !pageToken.isBlank());
        if (messages.isEmpty()) {
            return List.of();
        }

        StatusClassifier classifier = new StatusClassifier();
        CompanyRoleExtractor extractor = new CompanyRoleExtractor();
        Profile profile = gmail.users().getProfile(USER_ID).execute();
        String ownEmail = profile.getEmailAddress();
        String ownDisplayName = displayNameFromEmail(ownEmail);
        List<TrackedEmail> trackedEmails = new ArrayList<>();
        List<SkippedEmail> skippedEmails = new ArrayList<>();

        for (Message summary : messages) {
            // Fetch only selected headers, not message bodies.
            Message metadata = gmail.users()
                    .messages()
                    .get(USER_ID, summary.getId())
                    .setFormat("metadata")
                    .setMetadataHeaders(METADATA_HEADERS)
                    .execute();

            MessageDetails details = toMessageDetails(metadata, ownEmail, ownDisplayName);
            EmailRecord email = details.email();
            Status status = classifier.classify(email);
            if (status == Status.OTHER) {
                skippedEmails.add(new SkippedEmail(email.date(), details.rawSender(), details.rawSubject()));
                continue;
            }

            Source source = Source.from(email);
            CompanyRoleExtractor.CompanyRole companyRole = extractor.extract(email, source);
            trackedEmails.add(new TrackedEmail(
                    summary.getId(),
                    email,
                    companyRole.company(),
                    companyRole.role(),
                    status,
                    source,
                    details.rawSender(),
                    details.rawSubject(),
                    details.parsedDate().instant()));
        }

        printDiagnostics(messages.size(), skippedEmails);
        return trackedEmails;
    }

    private static MessageDetails toMessageDetails(Message message, String ownEmail, String ownDisplayName) {
        String rawDate = "";
        String rawSender = "";
        String rawSubject = "";
        String senderName = "";
        String senderEmail = "";
        String toName = "";
        String toEmail = "";
        String subject = "(no subject)";

        if (message.getPayload() != null && message.getPayload().getHeaders() != null) {
            for (MessagePartHeader header : message.getPayload().getHeaders()) {
                String name = header.getName();
                String value = header.getValue();

                if ("Date".equalsIgnoreCase(name)) {
                    rawDate = value;
                } else if ("From".equalsIgnoreCase(name)) {
                    rawSender = value;
                    Sender sender = parseSender(value);
                    senderName = sender.name();
                    senderEmail = sender.email();
                } else if ("To".equalsIgnoreCase(name)) {
                    Sender recipient = parseSender(firstAddress(value));
                    toName = recipient.name();
                    toEmail = recipient.email();
                } else if ("Subject".equalsIgnoreCase(name)) {
                    rawSubject = value;
                    subject = value;
                }
            }
        }

        ParsedDate parsedDate = parseEmailDate(rawDate, message.getInternalDate());
        EmailRecord email = new EmailRecord(
                parsedDate.formattedDate(),
                senderName,
                senderEmail,
                toName,
                toEmail,
                subject,
                "",
                ownEmail,
                ownDisplayName);
        return new MessageDetails(email, rawSender, rawSubject, parsedDate);
    }

    private static Sender parseSender(String fromHeader) {
        String sender = fromHeader == null ? "" : fromHeader.trim();
        Matcher matcher = FROM_HEADER_PATTERN.matcher(sender);
        if (matcher.matches()) {
            return new Sender(unquote(matcher.group(1).trim()), matcher.group(2).trim());
        }
        if (sender.contains("@")) {
            return new Sender("", sender);
        }
        return new Sender(unquote(sender), "");
    }

    private static String firstAddress(String headerValue) {
        if (headerValue == null) {
            return "";
        }
        return headerValue.split(",", 2)[0].trim();
    }

    private static String unquote(String value) {
        return value.replaceAll("^\"|\"$", "");
    }

    private static ParsedDate parseEmailDate(String rawDate, Long internalDate) {
        String cleaned = cleanEmailDate(rawDate);
        for (DateTimeFormatter formatter : EMAIL_DATE_FORMATTERS) {
            ZonedDateTime parsed = tryParseEmailDate(cleaned, formatter);
            if (parsed != null) {
                return new ParsedDate(parsed.format(DISPLAY_DATE_FORMATTER), parsed.toInstant());
            }
        }

        if (internalDate != null) {
            Instant fallback = Instant.ofEpochMilli(internalDate);
            String formatted = DISPLAY_DATE_FORMATTER.withZone(ZoneId.systemDefault()).format(fallback);
            return new ParsedDate(formatted, fallback);
        }

        return new ParsedDate("(no date)", Instant.EPOCH);
    }

    /** Returns null when this formatter does not fit, so the caller can try the next known email date shape. */
    private static ZonedDateTime tryParseEmailDate(String text, DateTimeFormatter formatter) {
        try {
            return ZonedDateTime.parse(text, formatter);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static String cleanEmailDate(String rawDate) {
        return (rawDate == null ? "" : rawDate)
                .replaceAll("\\s*\\([^)]*\\)", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static DateTimeFormatter emailDateFormatter(String pattern) {
        return new DateTimeFormatterBuilder()
                .parseCaseInsensitive()
                .appendPattern(pattern)
                .toFormatter(Locale.ENGLISH);
    }

    private static void printDiagnostics(int totalMessages, List<SkippedEmail> skippedEmails) {
        System.out.printf("Debug: Gmail query returned %d messages.%n", totalMessages);
        System.out.printf("Debug: classified OTHER and skipped %d messages.%n", skippedEmails.size());
    }

    private static String displayNameFromEmail(String email) {
        if (email == null || email.isBlank()) {
            return "";
        }
        String localPart = email.split("@", 2)[0];
        String[] words = localPart.split("[._-]+");
        StringBuilder displayName = new StringBuilder();
        for (String word : words) {
            if (word.isBlank()) {
                continue;
            }
            if (!displayName.isEmpty()) {
                displayName.append(' ');
            }
            displayName.append(Character.toUpperCase(word.charAt(0)));
            if (word.length() > 1) {
                displayName.append(word.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return displayName.toString();
    }

    static LocalDate applicationDate(TrackedEmail email) {
        try {
            return LocalDate.parse(email.record().date(), DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH));
        } catch (DateTimeParseException e) {
            return email.sortInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        }
    }

    private record Sender(String name, String email) {
    }

    private record ParsedDate(String formattedDate, Instant instant) {
    }

    private record MessageDetails(EmailRecord email, String rawSender, String rawSubject, ParsedDate parsedDate) {
    }

    private record SkippedEmail(String date, String sender, String subject) {
    }

    record TrackedEmail(
            String messageId,
            EmailRecord record,
            String company,
            String role,
            Status status,
            Source source,
            String rawSender,
            String rawSubject,
            Instant sortInstant) {
    }

    private record FieldValue(String field, String value) {}
}
