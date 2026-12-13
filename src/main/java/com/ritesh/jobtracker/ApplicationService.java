package com.ritesh.jobtracker;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

@Service
public class ApplicationService {
    private final ApplicationCsvStore store;

    public ApplicationService(ApplicationCsvStore store) { this.store = store; }

    public List<Application> list() throws IOException { return store.loadLenient(); }

    public Application add(String company, String role, String statusValue, LocalDate date, String notes) throws IOException {
        Status status = parseStatus(statusValue);
        return store.addManual(company, role, status, date == null ? LocalDate.now() : date, notes);
    }

    public Application edit(int id, String company, String role, String statusValue, String notes) throws IOException {
        Status status = parseStatus(statusValue);
        try {
            return store.update(id, existing -> existing
                    .withField("company", company)
                    .withField("role", role)
                    .withField("status", status.name())
                    .withField("notes", notes));
        } catch (IllegalArgumentException e) {
            if (e.getMessage() != null && e.getMessage().startsWith("No application with id")) {
                throw new ApplicationNotFoundException(id);
            }
            throw e;
        }
    }

    public void delete(int id) throws IOException {
        try {
            store.delete(id);
        } catch (IllegalArgumentException e) {
            throw new ApplicationNotFoundException(id);
        }
    }

    public ApplicationCsvStore.SyncResult sync(List<Application> emails) throws IOException { return store.sync(emails); }

    private static Status parseStatus(String value) {
        try {
            return Status.valueOf(value == null ? "" : value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadApplicationStatusException();
        }
    }

    public static class ApplicationNotFoundException extends RuntimeException {
        public ApplicationNotFoundException(int id) { super("No application with id " + id + "."); }
    }

    public static class BadApplicationStatusException extends RuntimeException {
        public BadApplicationStatusException() { super("Choose APPLIED, INTERVIEW, REJECTED, OFFER, or OTHER."); }
    }
}
