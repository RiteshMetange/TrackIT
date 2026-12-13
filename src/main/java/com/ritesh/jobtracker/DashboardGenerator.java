package com.ritesh.jobtracker;

import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds dashboard.html: one self-contained page (inline CSS and JavaScript, no external resources).
 * Text that comes from emails is untrusted, so it only reaches the page as escaped JSON (rendered by the
 * page with textContent) or as HTML-escaped text; it is never pasted into the markup as-is.
 */
public final class DashboardGenerator {
    private static final String TEMPLATE_RESOURCE = "/dashboard-template.html";
    private static final String EMPTY_MESSAGE = "No applications yet, run sync first.";
    private static final int WEEKS = 8;
    private static final List<String> KNOWN_SOURCES = java.util.Arrays.stream(Source.values())
            .map((Source source) -> source.name())
            .toList();
    private static final DateTimeFormatter GENERATED_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter WEEK_LABEL_FORMAT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
    private static final Pattern PLACEHOLDER = Pattern.compile("@@([A-Z_]+)@@");

    private DashboardGenerator() {
    }

    /** Writes the dashboard to target (UTF-8) and returns the path. */
    public static Path write(List<Application> applications, LocalDateTime generatedAt, Path target) throws IOException {
        Path parent = target.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(target, render(applications, generatedAt), StandardCharsets.UTF_8);
        return target;
    }

    /** Opens the file in the default browser. Returns false when this machine cannot do that. */
    public static boolean openInBrowser(Path file) {
        try {
            if (GraphicsEnvironment.isHeadless() || !Desktop.isDesktopSupported()) {
                return false;
            }
            Desktop desktop = Desktop.getDesktop();
            if (!desktop.isSupported(Desktop.Action.BROWSE)) {
                return false;
            }
            desktop.browse(file.toAbsolutePath().toUri());
            return true;
        } catch (IOException | UnsupportedOperationException | SecurityException e) {
            return false;
        }
    }

    public static String render(List<Application> applications, LocalDateTime generatedAt) throws IOException {
        List<Application> sorted = new ArrayList<>(applications);
        sorted.sort(Comparator.comparing((Application app) -> app.appliedDate(), Comparator.reverseOrder())
                .thenComparing((Application app) -> app.id(), Comparator.reverseOrder()));

        Map<Status, Integer> byStatus = statusCounts(sorted);
        boolean empty = sorted.isEmpty();

        Map<String, String> values = new LinkedHashMap<>();
        values.put("GENERATED", escapeHtml(generatedAt.format(GENERATED_FORMAT)));
        values.put("CARDS", cards(sorted.size(), byStatus));
        values.put("EMPTY_MESSAGE", empty ? "  <div class=\"card empty\">" + EMPTY_MESSAGE + "</div>\n" : "");
        values.put("STATUS_BARS", statusBars(byStatus, sorted.size()));
        values.put("SOURCE_BARS", sourceBars(sourceCounts(sorted), sorted.size()));
        values.put("WEEK_BARS", weekBars(generatedAt.toLocalDate(), weeklyCounts(sorted, generatedAt.toLocalDate())));
        values.put("TABLE_ATTR", empty ? " hidden" : "");
        values.put("DATA", toJson(sorted));
        return fillTemplate(loadTemplate(), values);
    }

    // ---------- statistics ----------

    public static Map<Status, Integer> statusCounts(List<Application> applications) {
        Map<Status, Integer> counts = new EnumMap<>(Status.class);
        for (Status status : Status.values()) {
            counts.put(status, 0);
        }
        for (Application app : applications) {
            Status status = app.status();
            Integer existing = counts.get(status);
            counts.put(status, existing == null ? 1 : existing + 1);
        }
        return counts;
    }

    public static Map<String, Integer> sourceCounts(List<Application> applications) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String known : KNOWN_SOURCES) {
            counts.put(known, 0);
        }
        for (Application app : applications) {
            String source = SourceDetector.canonicalName(app.source());
            Integer existing = counts.get(source);
            counts.put(source, existing == null ? 1 : existing + 1);
        }
        return counts;
    }

    /** Applications per week for the last 8 weeks, oldest first; the last entry is the week containing today. */
    public static List<Integer> weeklyCounts(List<Application> applications, LocalDate today) {
        LocalDate thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        List<Integer> counts = new ArrayList<>();
        for (int i = WEEKS - 1; i >= 0; i--) {
            LocalDate start = thisMonday.minusWeeks(i);
            LocalDate end = start.plusDays(6);
            int count = 0;
            for (Application app : applications) {
                LocalDate date = app.appliedDate();
                if (!date.isBefore(start) && !date.isAfter(end)) {
                    count++;
                }
            }
            counts.add(count);
        }
        return counts;
    }

    // ---------- HTML pieces (numbers and escaped labels only) ----------

    private static String cards(int total, Map<Status, Integer> byStatus) {
        StringBuilder html = new StringBuilder();
        html.append(card("Total applications", total, ""));
        html.append(card("Waiting for reply", byStatus.get(Status.APPLIED), "s-applied"));
        html.append(card("Interviews", byStatus.get(Status.INTERVIEW), "s-interview"));
        html.append(card("Offers", byStatus.get(Status.OFFER), "s-offer"));
        html.append(card("Rejected", byStatus.get(Status.REJECTED), "s-rejected"));
        return html.toString();
    }

    private static String card(String label, int value, String cssClass) {
        return "    <div class=\"card stat " + cssClass + "\"><div class=\"label\">" + escapeHtml(label)
                + "</div><div class=\"value\">" + value + "</div></div>\n";
    }

    private static String statusBars(Map<Status, Integer> byStatus, int total) {
        StringBuilder html = new StringBuilder();
        for (Status status : Status.values()) {
            String name = status.name();
            html.append(barRow(titleCase(name), byStatus.get(status), total, "s-" + name.toLowerCase(Locale.ROOT)));
        }
        return html.toString();
    }

    private static String sourceBars(Map<String, Integer> bySource, int total) {
        StringBuilder html = new StringBuilder();
        for (Map.Entry<String, Integer> entry : bySource.entrySet()) {
            if (entry.getValue() > 0) {
                html.append(barRow(SourceDetector.displayName(entry.getKey()), entry.getValue(), total, ""));
            }
        }
        if (html.length() == 0) {
            html.append("      <p class=\"muted-note\">Nothing to show yet.</p>\n");
        }
        return html.toString();
    }

    private static String weekBars(LocalDate today, List<Integer> weekly) {
        LocalDate thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        int max = 0;
        for (int count : weekly) {
            max = Math.max(max, count);
        }
        StringBuilder html = new StringBuilder();
        for (int i = 0; i < weekly.size(); i++) {
            LocalDate start = thisMonday.minusWeeks(WEEKS - 1L - i);
            html.append(barRow(start.format(WEEK_LABEL_FORMAT), weekly.get(i), max, ""));
        }
        return html.toString();
    }

    private static String barRow(String label, int count, int scale, String cssClass) {
        double percent = scale <= 0 ? 0 : 100.0 * count / scale;
        return "      <div class=\"bar-row\"><span class=\"bar-label\">" + escapeHtml(label)
                + "</span><div class=\"bar-track\"><div class=\"bar-fill " + cssClass + "\" style=\"width:"
                + String.format(Locale.ROOT, "%.1f", percent) + "%\"></div></div><span class=\"bar-count\">"
                + count + "</span></div>\n";
    }

    private static String titleCase(String value) {
        if (value.isEmpty()) {
            return value;
        }
        return value.substring(0, 1).toUpperCase(Locale.ROOT) + value.substring(1).toLowerCase(Locale.ROOT);
    }

    // ---------- escaping ----------

    /** Escapes text for use inside HTML element content or a quoted attribute. */
    public static String escapeHtml(String value) {
        StringBuilder out = new StringBuilder(value.length() + 16);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    /**
     * The data block is JSON inside a script tag. Besides normal JSON escaping, "<", ">" and "&" are written as
     * unicode escapes so that nothing in an email can close the script tag or start a new tag.
     */
    static String toJson(List<Application> applications) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < applications.size(); i++) {
            Application app = applications.get(i);
            if (i > 0) {
                json.append(',');
            }
            json.append('{');
            appendNumber(json, "id", app.id()).append(',');
            appendString(json, "date", app.appliedDate().toString()).append(',');
            appendString(json, "company", app.company()).append(',');
            appendString(json, "role", app.role()).append(',');
            appendString(json, "status", app.status().name()).append(',');
            appendString(json, "source", app.source()).append(',');
            appendString(json, "sourceLabel", SourceDetector.displayName(app.source())).append(',');
            appendString(json, "notes", app.notes()).append(',');
            appendString(json, "subject", app.subject()).append(',');
            appendString(json, "sender", app.sender()).append(',');
            json.append("\"edited\":").append(app.userEdited());
            json.append('}');
        }
        return json.append(']').toString();
    }

    private static StringBuilder appendNumber(StringBuilder json, String key, int value) {
        return json.append('"').append(key).append("\":").append(value);
    }

    private static StringBuilder appendString(StringBuilder json, String key, String value) {
        json.append('"').append(key).append("\":\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                case '<', '>', '&', '\u2028', '\u2029' -> json.append(String.format("\\u%04x", (int) c));
                default -> {
                    if (c < 0x20) {
                        json.append(String.format("\\u%04x", (int) c));
                    } else {
                        json.append(c);
                    }
                }
            }
        }
        return json.append('"');
    }

    // ---------- template ----------

    private static String loadTemplate() throws IOException {
        try (InputStream stream = DashboardGenerator.class.getResourceAsStream(TEMPLATE_RESOURCE)) {
            if (stream == null) {
                throw new IOException("Missing resource " + TEMPLATE_RESOURCE + " (src/main/resources/dashboard-template.html)");
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** One pass over the template, so text inside an inserted value is never mistaken for a placeholder. */
    private static String fillTemplate(String template, Map<String, String> values) {
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder out = new StringBuilder(template.length() + 4096);
        while (matcher.find()) {
            String value = values.get(matcher.group(1));
            matcher.appendReplacement(out, Matcher.quoteReplacement(value == null ? matcher.group() : value));
        }
        matcher.appendTail(out);
        return out.toString();
    }
}
