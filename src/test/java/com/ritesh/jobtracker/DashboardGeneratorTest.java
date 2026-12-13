package com.ritesh.jobtracker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DashboardGeneratorTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 18, 30);

    private static Application app(int id, String date, String company, String role, Status status, String source,
            String notes, boolean edited) {
        return new Application(id, "msg" + id, LocalDate.parse(date), company, role, status, source,
                "sender@example.com", "Subject " + id, notes, edited);
    }

    private static int occurrences(String text, String part) {
        int count = 0;
        for (int i = text.indexOf(part); i >= 0; i = text.indexOf(part, i + part.length())) {
            count++;
        }
        return count;
    }

    private static List<Application> sample() {
        return List.of(
                app(1, "2026-12-04", "Acme", "Developer", Status.APPLIED, "DIRECT", "", false),
                app(2, "2026-12-02", "Globex", "Analyst", Status.APPLIED, "INDEED", "", false),
                app(3, "2026-11-20", "Initech", "Tester", Status.INTERVIEW, "WORKDAY", "call Monday", true),
                app(4, "2026-11-10", "Umbrella", "Consultant", Status.REJECTED, "DIRECT", "", false),
                app(5, "2026-11-09", "Hooli", "Engineer", Status.REJECTED, "SENT", "", false),
                app(6, "2026-10-01", "Nokia", "ABAP Developer", Status.OFFER, "MANUAL", "", true));
    }

    @Test
    void countsPerStatusAreCorrect() {
        Map<Status, Integer> counts = DashboardGenerator.statusCounts(sample());

        assertEquals(2, counts.get(Status.APPLIED));
        assertEquals(1, counts.get(Status.INTERVIEW));
        assertEquals(1, counts.get(Status.OFFER));
        assertEquals(2, counts.get(Status.REJECTED));
        assertEquals(0, counts.get(Status.OTHER));
    }

    @Test
    void pageShowsTheCountsInItsCards() throws IOException {
        String html = DashboardGenerator.render(sample(), NOW);

        assertTrue(html.contains("<div class=\"label\">Total applications</div><div class=\"value\">6</div>"));
        assertTrue(html.contains("<div class=\"label\">Waiting for reply</div><div class=\"value\">2</div>"));
        assertTrue(html.contains("<div class=\"label\">Interviews</div><div class=\"value\">1</div>"));
        assertTrue(html.contains("<div class=\"label\">Offers</div><div class=\"value\">1</div>"));
        assertTrue(html.contains("<div class=\"label\">Rejected</div><div class=\"value\">2</div>"));
        assertTrue(html.contains("Last generated: 2026-12-05 18:30"));
        assertFalse(html.contains("No applications yet"));
    }

    @Test
    void scriptTagsAndQuotesInCsvValuesAreEscaped() throws IOException {
        String evil = "<script>alert(1)</script>";
        List<Application> apps = List.of(
                app(1, "2026-12-01", evil + " \"Corp\" 'Ltd'", evil + "\"role\"", Status.APPLIED, "DIRECT",
                        "note </script><img src=x onerror=alert(2)>", false));

        String html = DashboardGenerator.render(apps, NOW);

        assertFalse(html.contains(evil), "raw script tag must never appear");
        assertFalse(html.contains("<img src=x"), "raw tag from notes must never appear");
        assertTrue(html.contains("\\u003cscript\\u003ealert(1)\\u003c/script\\u003e"));
        assertTrue(html.contains("\\\"Corp\\\""), "double quotes must be escaped inside the JSON string");
        // Only the page's own two script blocks may exist: the data block and the code block.
        assertEquals(2, occurrences(html, "<script"));
        assertEquals(2, occurrences(html, "</script>"));
    }

    @Test
    void unknownSourceNamesDisplayAsOtherAndRemainJsonEscaped() throws IOException {
        List<Application> apps = List.of(
                app(1, "2026-12-01", "Acme", "Dev", Status.APPLIED, "<img src=x onerror=alert(1)>", "", false));

        String html = DashboardGenerator.render(apps, NOW);

        assertFalse(html.contains("<img src=x"));
        assertTrue(html.contains("Other"));
        assertTrue(html.contains("\\u003cimg src=x onerror=alert(1)\\u003e"));
    }

    @Test
    void placeholderTextInsideDataIsNotReplacedAgain() throws IOException {
        List<Application> apps = List.of(
                app(1, "2026-12-01", "@@GENERATED@@", "@@CARDS@@", Status.APPLIED, "DIRECT", "", false));

        String html = DashboardGenerator.render(apps, NOW);

        assertTrue(html.contains("@@GENERATED@@"), "text from the CSV must stay exactly as written");
        assertEquals(1, occurrences(html, "Last generated: 2026-12-05 18:30"));
    }

    @Test
    void emptyListGivesAValidPageWithTheEmptyMessage() throws IOException {
        String html = DashboardGenerator.render(List.of(), NOW);

        assertTrue(html.startsWith("<!DOCTYPE html>"));
        assertTrue(html.trim().endsWith("</html>"));
        assertTrue(html.contains("No applications yet, run sync first."));
        assertTrue(html.contains("<script type=\"application/json\" id=\"app-data\">[]</script>"));
        assertTrue(html.contains("id=\"tableSection\" hidden"));
        assertFalse(html.contains("@@"), "every placeholder must be filled");
    }

    @Test
    void emptyCsvFileProducesTheEmptyPage(@TempDir Path dir) throws IOException {
        ApplicationCsvStore store = new ApplicationCsvStore(dir.resolve("applications.csv"));

        String html = DashboardGenerator.render(store.loadLenient(), NOW);

        assertTrue(html.contains("No applications yet, run sync first."));
        assertTrue(Files.exists(dir.resolve("applications.csv")), "header-only file is created on first read");
    }

    @Test
    void unknownStatusInTheCsvShowsAsOtherInsteadOfFailing(@TempDir Path dir) throws IOException {
        Path csv = dir.resolve("applications.csv");
        Files.writeString(csv, String.join("\r\n",
                String.join(",", ApplicationCsvStore.COLUMNS),
                "1,m1,2026-12-01,Acme,Developer,Interviewing??,DIRECT,s,subj,,0",
                "2,m2,2026-12-02,Globex,Analyst,applied,INDEED,s,subj,,1",
                ""), StandardCharsets.UTF_8);
        ApplicationCsvStore store = new ApplicationCsvStore(csv);

        List<Application> apps = store.loadLenient();

        assertEquals(Status.OTHER, apps.get(0).status());
        assertEquals(Status.APPLIED, apps.get(1).status());
        assertEquals(1, DashboardGenerator.statusCounts(apps).get(Status.OTHER));
        assertTrue(DashboardGenerator.render(apps, NOW).contains("\"status\":\"OTHER\""));
    }

    @Test
    void weeklyCountsCoverTheLastEightWeeks() {
        // 2026-12-05 is a Saturday, so the current week runs Monday 2026-11-30 to Sunday 2026-12-06.
        List<Application> apps = List.of(
                app(1, "2026-12-04", "A", "R", Status.APPLIED, "DIRECT", "", false),
                app(2, "2026-11-30", "B", "R", Status.APPLIED, "DIRECT", "", false),
                app(3, "2026-11-29", "C", "R", Status.APPLIED, "DIRECT", "", false),
                app(4, "2026-10-12", "D", "R", Status.APPLIED, "DIRECT", "", false),
                app(5, "2026-10-11", "E", "R", Status.APPLIED, "DIRECT", "", false),
                app(6, "2026-12-07", "F", "R", Status.APPLIED, "DIRECT", "", false));

        List<Integer> weekly = DashboardGenerator.weeklyCounts(apps, LocalDate.of(2026, 12, 5));

        assertEquals(8, weekly.size());
        assertEquals(2, weekly.get(7), "this week: Nov 30 and Dec 4");
        assertEquals(1, weekly.get(6), "previous week: Nov 29");
        assertEquals(1, weekly.get(0), "oldest week starts Oct 12");
        assertEquals(0, weekly.get(1));
    }

    @Test
    void sourceBreakdownCountsKnownSources() {
        Map<String, Integer> counts = DashboardGenerator.sourceCounts(sample());

        assertEquals(2, counts.get("OTHER"));
        assertEquals(1, counts.get("INDEED"));
        assertEquals(1, counts.get("WORKDAY"));
        assertEquals(1, counts.get("SENT"));
        assertEquals(1, counts.get("MANUAL"));
    }

    @Test
    void writeCreatesAUtf8FileWithSpecialCharacters(@TempDir Path dir) throws IOException {
        Path target = dir.resolve("dashboard.html");
        List<Application> apps = List.of(
                app(1, "2026-12-01", "Müller & Söhne – GmbH", "Entwickler", Status.APPLIED, "DIRECT", "", false));

        DashboardGenerator.write(apps, NOW, target);

        String html = Files.readString(target, StandardCharsets.UTF_8);
        assertTrue(html.contains("Müller \\u0026 Söhne – GmbH"));
        assertTrue(html.contains("<meta charset=\"utf-8\">"));
    }
}
