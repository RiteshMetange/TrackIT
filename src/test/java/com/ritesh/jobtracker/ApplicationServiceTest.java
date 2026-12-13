package com.ritesh.jobtracker;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ApplicationServiceTest {
    @TempDir Path tempDir;

    @Test
    void editChangesFieldsAndMarksRowUserEdited() throws Exception {
        ApplicationCsvStore store = new ApplicationCsvStore(tempDir.resolve("applications.csv"));
        Application app = store.addManual("Old Co", "Old Role", Status.APPLIED, LocalDate.of(2026, 1, 2), "old note");
        ApplicationService service = new ApplicationService(store);

        Application updated = service.edit(app.id(), "New Co", "New Role", "interview", "updated note");

        assertEquals("New Co", updated.company());
        assertEquals("New Role", updated.role());
        assertEquals(Status.INTERVIEW, updated.status());
        assertEquals("updated note", updated.notes());
        assertTrue(updated.userEdited());
        assertTrue(store.load().getFirst().userEdited());
    }

    @Test
    void deleteRemovesTheRequestedRow() throws Exception {
        ApplicationCsvStore store = new ApplicationCsvStore(tempDir.resolve("applications.csv"));
        Application first = store.addManual("One", "Role", Status.APPLIED, LocalDate.now(), "");
        store.addManual("Two", "Role", Status.OFFER, LocalDate.now(), "");
        ApplicationService service = new ApplicationService(store);

        service.delete(first.id());

        assertEquals(List.of("Two"), service.list().stream().map(app -> app.company()).toList());
    }

    @Test
    void invalidStatusAndWrongIdHaveFriendlyErrors() throws Exception {
        ApplicationCsvStore store = new ApplicationCsvStore(tempDir.resolve("applications.csv"));
        ApplicationService service = new ApplicationService(store);

        assertThrows(ApplicationService.BadApplicationStatusException.class,
                () -> service.add("Acme", "Role", "hired??", LocalDate.now(), ""));
        assertThrows(ApplicationService.ApplicationNotFoundException.class, () -> service.delete(99));
    }
}
