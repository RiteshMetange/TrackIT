package com.ritesh.jobtracker;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ApplicationCsvStoreTest {
    @TempDir Path tempDir;

    private ApplicationCsvStore store() { return new ApplicationCsvStore(tempDir.resolve("applications.csv")); }

    @Test
    void commandArgumentsKeepQuotedValuesWithSpaces() {
        assertEquals(List.of("edit", "5", "company=Team Computers"),
                Main.parseCommandArguments(new String[]{"edit 5 company=\"Team Computers\""}));
        assertEquals(List.of("edit", "5", "company=Team Computers"),
                Main.parseCommandArguments(new String[]{"edit", "5", "company=\"Team Computers\""}));
        assertEquals(List.of("edit", "5", "company=Team Computers"),
                Main.parseCommandArguments(new String[]{"edit", "5", "company=\"Team", "Computers\""}));
    }

    @Test
    void createsBomCsvAndSyncIsIdempotent() throws Exception {
        ApplicationCsvStore store = store();
        Application first = gmail(0, "m1", "Acme", "Engineer", Status.APPLIED);
        assertEquals(new ApplicationCsvStore.SyncResult(1, 0), store.sync(List.of(first)));
        assertEquals(new ApplicationCsvStore.SyncResult(0, 1), store.sync(List.of(first)));
        List<Application> rows = store.load();
        assertEquals(1, rows.size());
        assertEquals(1, rows.getFirst().id());
        assertEquals(0xEF, Files.readAllBytes(tempDir.resolve("applications.csv"))[0] & 0xFF);
    }

    @Test
    void editSetsUserEditedAndSyncPreservesUserChanges() throws Exception {
        ApplicationCsvStore store = store();
        store.sync(List.of(gmail(0, "m1", "Original", "Role", Status.APPLIED)));
        List<Application> rows = store.load();
        rows.set(0, rows.get(0).withField("company", "Edited"));
        rows.set(0, rows.get(0).withField("role", "Edited role"));
        rows.set(0, rows.get(0).withField("status", "interview"));
        store.write(rows);
        store.sync(List.of(gmail(0, "m1", "New Gmail company", "New role", Status.REJECTED)));
        Application result = store.load().getFirst();
        assertEquals("Edited", result.company());
        assertEquals("Edited role", result.role());
        assertEquals(Status.INTERVIEW, result.status());
        assertTrue(result.userEdited());
    }

    @SuppressWarnings("null")
    @Test
    void addDeleteKeepIdsUniqueAndMaxIdIsUsed() throws Exception {
        ApplicationCsvStore store = store();
        store.write(List.of(new Application(5, "", LocalDate.of(2026, 1, 1), "Existing", "Role", Status.APPLIED,
                "MANUAL", "", "", "", false)));
        Application first = store.addManual("Nokia", "ABAP Developer", Status.APPLIED, LocalDate.of(2026, 10, 8), "");
        Application second = store.addManual("Acme", "Dev", Status.INTERVIEW, LocalDate.now(), "");
        assertEquals(6, first.id());
        assertEquals(7, second.id());
        store.delete(6);
        assertEquals(List.of(5, 7), store.load().stream().map(Application::id).toList());
    }

    @Test
    void quotedCommaAndNewlineValuesSurviveRoundTrip() throws Exception {
        ApplicationCsvStore store = store();
        String value = "Team, \"Computers\"\nRecruitment";
        store.write(List.of(new Application(1, "msg", LocalDate.of(2026, 10, 8), value, "ABAP", Status.APPLIED,
                "DIRECT", "sender", "subject", "note, with quote \"", false)));
        Application actual = store.load().getFirst();
        assertEquals(value, actual.company());
        assertEquals("note, with quote \"", actual.notes());
    }

    @Test
    void normalizesExcelSpacesAndLowercaseStatusAndRejectsInvalidStatus() throws Exception {
        Path csv = tempDir.resolve("applications.csv");
        Files.writeString(csv, "\uFEFFid,gmail_message_id,applied_date,company,role,status,source,sender,subject,notes,user_edited\n"
                + " 1 , , 2026-10-08 , Nokia , Developer , interview , MANUAL , , , , 0 \n", StandardCharsets.UTF_8);
        Application row = store().load().getFirst();
        assertEquals(Status.INTERVIEW, row.status());
        assertEquals("", row.notes());
        assertThrows(IllegalArgumentException.class, () -> row.withField("status", "INVALID"));
    }

    private Application gmail(int id, String messageId, String company, String role, Status status) {
        return new Application(id, messageId, LocalDate.of(2026, 10, 8), company, role, status,
                "DIRECT", "sender@example.com", "Application received", "", false);
    }
}
