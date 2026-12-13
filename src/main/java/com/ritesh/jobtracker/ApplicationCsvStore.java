// package com.ritesh.jobtracker;

// import org.apache.commons.csv.CSVFormat;
// import org.apache.commons.csv.CSVParser;
// import org.apache.commons.csv.CSVPrinter;
// import org.apache.commons.csv.CSVRecord;

// import java.io.BufferedReader;
// import java.io.BufferedWriter;
// import java.io.IOException;
// import java.nio.charset.StandardCharsets;
// import java.nio.file.AtomicMoveNotSupportedException;
// import java.nio.file.Files;
// import java.nio.file.Path;
// import java.nio.file.StandardCopyOption;
// import java.time.LocalDate;
// import java.util.ArrayList;
// import java.util.HashSet;
// import java.util.List;
// import java.util.Locale;
// import java.util.Set;

// public class ApplicationCsvStore {
//     public static final List<String> COLUMNS = List.of("id", "gmail_message_id", "applied_date", "company", "role",
//             "status", "source", "sender", "subject", "notes", "user_edited");
//     private static final String ACCESS_ERROR = "Can't access applications.csv. Close it in Excel and try again.";
//     private static final CSVFormat READ_FORMAT = CSVFormat.DEFAULT.builder().setHeader(COLUMNS.toArray(String[]::new))
//             .setSkipHeaderRecord(true).get();
//     private static final CSVFormat WRITE_FORMAT = CSVFormat.DEFAULT.builder().setHeader(COLUMNS.toArray(String[]::new)).get();
//     private final Path path;
//     private final Path tempPath;

//     public ApplicationCsvStore(Path path) {
//         this.path = path;
//         this.tempPath = path.resolveSibling(path.getFileName() + ".tmp");
//     }

//     public List<Application> load() throws IOException {
//         if (!Files.exists(path)) {
//             List<Application> empty = new ArrayList<>();
//             write(empty);
//             return empty;
//         }
//         try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
//             reader.mark(1);
//             if (reader.read() != '\uFEFF') reader.reset();
//             try (CSVParser parser = READ_FORMAT.parse(reader)) {
//                 List<Application> applications = new ArrayList<>();
//                 Set<Integer> ids = new HashSet<>();
//                 for (CSVRecord row : parser) {
//                     int id = Integer.parseInt(value(row, "id").trim());
//                     if (!ids.add(id)) throw new IllegalArgumentException("Duplicate application id: " + id);
//                     String dateText = value(row, "applied_date").trim();
//                     Status status = Status.valueOf(value(row, "status").trim().toUpperCase(Locale.ROOT));
//                     String edited = value(row, "user_edited").trim();
//                     applications.add(new Application(id, value(row, "gmail_message_id").trim(),
//                             LocalDate.parse(dateText), value(row, "company").trim(), value(row, "role").trim(), status,
//                             value(row, "source").trim(), value(row, "sender").trim(), value(row, "subject").trim(),
//                             value(row, "notes").trim(), edited.equals("1") || edited.equalsIgnoreCase("true")));
//                 }
//                 return applications;
//             }
//         } catch (IOException e) {
//             throw new CsvAccessException(ACCESS_ERROR, e);
//         } catch (RuntimeException e) {
//             throw new IOException("applications.csv contains an invalid row: " + e.getMessage(), e);
//         }
//     }

//     private String value(CSVRecord row, String column) {
//         return row.isMapped(column) && row.isSet(column) ? row.get(column) : "";
//     }

//     public void write(List<Application> applications) throws IOException {
//         try {
//             Path parent = path.toAbsolutePath().getParent();
//             if (parent != null) Files.createDirectories(parent);
//             try (BufferedWriter writer = Files.newBufferedWriter(tempPath, StandardCharsets.UTF_8)) {
//                 writer.write('\uFEFF');
//                 try (CSVPrinter printer = new CSVPrinter(writer, WRITE_FORMAT)) {
//                     for (Application app : applications) {
//                         printer.printRecord(app.id(), app.gmailMessageId(), app.appliedDate(), app.company(), app.role(),
//                                 app.status().name(), app.source(), app.sender(), app.subject(), app.notes(), app.userEdited() ? 1 : 0);
//                     }
//                 }
//             }
//             try {
//                 Files.move(tempPath, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
//             } catch (AtomicMoveNotSupportedException e) {
//                 Files.move(tempPath, path, StandardCopyOption.REPLACE_EXISTING);
//             }
//         } catch (IOException e) {
//             throw new CsvAccessException(ACCESS_ERROR, e);
//         }
//     }

//     public int nextId(List<Application> applications) {
//         int maxId = 0;
//         for (Application app : applications) {
//             maxId = Math.max(maxId, app.id());
//         }
//         return maxId + 1;
//     }

//     public SyncResult sync(List<Application> incoming) throws IOException {
//         List<Application> saved = load();
//         Set<String> existing = new HashSet<>();
//         for (Application app : saved) if (!app.gmailMessageId().isBlank()) existing.add(app.gmailMessageId());
//         int added = 0;
//         int alreadySaved = 0;
//         for (Application app : incoming) {
//             String messageId = app.gmailMessageId();
//             if (messageId.isBlank() || !existing.add(messageId)) {
//                 alreadySaved++;
//                 continue;
//             }
//             saved.add(new Application(nextId(saved), messageId, app.appliedDate(), app.company(), app.role(), app.status(),
//                     app.source(), app.sender(), app.subject(), "", false));
//             added++;
//         }
//         write(saved);
//         return new SyncResult(added, alreadySaved);
//     }

//     public record SyncResult(int added, int alreadySaved) {}

//     public Application addManual(String company, String role, Status status, LocalDate date, String notes) throws IOException {
//         List<Application> applications = load();
//         Application app = new Application(nextId(applications), "", date, company, role, status,
//                 "MANUAL", "", "", notes, false);
//         applications.add(app);
//         write(applications);
//         return app;
//     }

//     public void delete(int id) throws IOException {
//         List<Application> applications = load();
//         if (!applications.removeIf(app -> app.id() == id)) throw new IllegalArgumentException("No application with id " + id + ".");
//         write(applications);
//     }

//     public static class CsvAccessException extends IOException {
//         public CsvAccessException(String message, Throwable cause) { super(message, cause); }
//     }
// }



package com.ritesh.jobtracker;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ApplicationCsvStore {
    private static final Object FILE_LOCK = new Object();
    public static final List<String> COLUMNS = List.of("id", "gmail_message_id", "applied_date", "company", "role",
            "status", "source", "sender", "subject", "notes", "user_edited");
    private static final String ACCESS_ERROR = "Can't access applications.csv. Close it in Excel and try again.";
    private static final CSVFormat READ_FORMAT = CSVFormat.DEFAULT.builder().setHeader(COLUMNS.toArray(String[]::new))
            .setSkipHeaderRecord(true).get();
    private static final CSVFormat WRITE_FORMAT = CSVFormat.DEFAULT.builder().setHeader(COLUMNS.toArray(String[]::new)).get();
    private static final String ENCODING_ERROR = "applications.csv is not saved as UTF-8. In Excel use Save As > CSV UTF-8.";
    // ISO first (what we write), then the shapes Excel may save after you edit a date (day first, as in India).
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            dateFormat("d-M-uuuu"),
            dateFormat("d/M/uuuu"),
            dateFormat("uuuu/M/d"),
            dateFormat("d-MMM-uuuu"),
            dateFormat("d-MMM-uu"),
            dateFormat("d MMM uuuu"));
    private final Path path;
    private final Path tempPath;

    public ApplicationCsvStore(Path path) {
        this.path = path;
        this.tempPath = path.resolveSibling(path.getFileName() + ".tmp");
    }

    public List<Application> load() throws IOException {
        return load(false);
    }

    /** Loads the CSV for display, mapping unknown status text to OTHER while preserving the row. */
    public List<Application> loadLenient() throws IOException {
        return load(true);
    }

    private List<Application> load(boolean lenientStatuses) throws IOException {
        if (!Files.exists(path)) {
            List<Application> empty = new ArrayList<>();
            write(empty);
            return empty;
        }
        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            reader.mark(1);
            if (reader.read() != '\uFEFF') reader.reset();
            try (CSVParser parser = READ_FORMAT.parse(reader)) {
                List<Application> applications = new ArrayList<>();
                Set<Integer> ids = new HashSet<>();
                for (CSVRecord row : parser) {
                    int id = Integer.parseInt(value(row, "id").trim());
                    if (!ids.add(id)) throw new IllegalArgumentException("Duplicate application id: " + id);
                    String dateText = value(row, "applied_date").trim();
                    Status status = parseStatus(value(row, "status"), lenientStatuses);
                    String edited = value(row, "user_edited").trim();
                    applications.add(new Application(id, value(row, "gmail_message_id").trim(),
                            parseDate(dateText), value(row, "company").trim(), value(row, "role").trim(), status,
                            value(row, "source").trim(), value(row, "sender").trim(), value(row, "subject").trim(),
                            value(row, "notes").trim(), edited.equals("1") || edited.equalsIgnoreCase("true")));
                }
                return applications;
            }
        } catch (CharacterCodingException e) {
            throw new InvalidCsvException(ENCODING_ERROR, e);
        } catch (IOException e) {
            throw new CsvAccessException(ACCESS_ERROR, e);
        } catch (UncheckedIOException e) {
            // The CSV parser reports read problems this way while iterating rows.
            if (e.getCause() instanceof CharacterCodingException) {
                throw new InvalidCsvException(ENCODING_ERROR, e);
            }
            throw new CsvAccessException(ACCESS_ERROR, e);
        } catch (RuntimeException e) {
            throw new InvalidCsvException("applications.csv contains an invalid row: " + e.getMessage(), e);
        }
    }

    private static Status parseStatus(String value, boolean lenient) {
        try {
            return Status.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            if (lenient) return Status.OTHER;
            throw e;
        }
    }

    private static DateTimeFormatter dateFormat(String pattern) {
        return new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(pattern)
                .toFormatter(Locale.ENGLISH);
    }

    private static LocalDate parseDate(String text) {
        for (DateTimeFormatter format : DATE_FORMATS) {
            LocalDate date = tryParseDate(text, format);
            if (date != null) return date;
        }
        throw new IllegalArgumentException("Unreadable date '" + text + "'. Use yyyy-MM-dd.");
    }

    private static LocalDate tryParseDate(String text, DateTimeFormatter format) {
        try {
            return LocalDate.parse(text, format);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private String value(CSVRecord row, String column) {
        return row.isMapped(column) && row.isSet(column) ? row.get(column) : "";
    }

    public void write(List<Application> applications) throws IOException {
        synchronized (FILE_LOCK) {
            try {
                Path parent = path.toAbsolutePath().getParent();
                if (parent != null) Files.createDirectories(parent);
                try (BufferedWriter writer = Files.newBufferedWriter(tempPath, StandardCharsets.UTF_8)) {
                    writer.write('\uFEFF');
                    try (CSVPrinter printer = new CSVPrinter(writer, WRITE_FORMAT)) {
                        for (Application app : applications) {
                            printer.printRecord(app.id(), app.gmailMessageId(), app.appliedDate(), app.company(), app.role(),
                                    app.status().name(), app.source(), app.sender(), app.subject(), app.notes(), app.userEdited() ? 1 : 0);
                        }
                    }
                }
                try {
                    Files.move(tempPath, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(tempPath, path, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                throw new CsvAccessException(ACCESS_ERROR, e);
            }
        }
    }

    public int nextId(List<Application> applications) {
        int maxId = 0;
        for (Application app : applications) {
            maxId = Math.max(maxId, app.id());
        }
        return maxId + 1;
    }

    public SyncResult sync(List<Application> incoming) throws IOException {
        synchronized (FILE_LOCK) {
            List<Application> saved = loadLenient();
            Set<String> existing = new HashSet<>();
            for (Application app : saved) if (!app.gmailMessageId().isBlank()) existing.add(app.gmailMessageId());
            int added = 0;
            int alreadySaved = 0;
            for (Application app : incoming) {
                String messageId = app.gmailMessageId();
                if (messageId.isBlank() || !existing.add(messageId)) {
                    alreadySaved++;
                    continue;
                }
                saved.add(new Application(nextId(saved), messageId, app.appliedDate(), app.company(), app.role(), app.status(),
                        app.source(), app.sender(), app.subject(), "", false));
                added++;
            }
            write(saved);
            return new SyncResult(added, alreadySaved);
        }
    }

    public record SyncResult(int added, int alreadySaved) {}

    public Application addManual(String company, String role, Status status, LocalDate date, String notes) throws IOException {
        synchronized (FILE_LOCK) {
            List<Application> applications = loadLenient();
            Application app = new Application(nextId(applications), "", date, company, role, status,
                    "MANUAL", "", "", notes, false);
            applications.add(app);
            write(applications);
            return app;
        }
    }

    public Application update(int id, java.util.function.UnaryOperator<Application> change) throws IOException {
        synchronized (FILE_LOCK) {
            List<Application> applications = loadLenient();
            for (int i = 0; i < applications.size(); i++) {
                if (applications.get(i).id() == id) {
                    Application updated = change.apply(applications.get(i));
                    applications.set(i, updated);
                    write(applications);
                    return updated;
                }
            }
            throw new IllegalArgumentException("No application with id " + id + ".");
        }
    }

    public void delete(int id) throws IOException {
        synchronized (FILE_LOCK) {
            List<Application> applications = loadLenient();
            if (!applications.removeIf(app -> app.id() == id)) throw new IllegalArgumentException("No application with id " + id + ".");
            write(applications);
        }
    }

    /** The file could be opened but its content is not usable (bad row, wrong encoding). */
    public static class InvalidCsvException extends IOException {
        private static final long serialVersionUID = 1L;
        public InvalidCsvException(String message, Throwable cause) { super(message, cause); }
    }

    public static class CsvAccessException extends IOException {
        private static final long serialVersionUID = 1L;
        public CsvAccessException(String message, Throwable cause) { super(message, cause); }
    }
}
