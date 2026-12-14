package com.sms.studentmanagement.service;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.sql.DataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * OPS-01: পূর্ণ ডাটাবেস ব্যাকআপ (সব table, SQL) ও রিস্টোর।
 *
 * <p>ব্যাকএন্ড image-এ `mysqldump` নেই, তাই JDBC দিয়ে একই ধরনের SQL ফাইল তৈরি হয়:
 * প্রতি table-এ `DROP TABLE IF EXISTS` + `SHOW CREATE TABLE` + সব row-এর `INSERT`।
 * restore শুধু এই ফরম্যাটই নেয় — statement whitelist আছে, তাই ইচ্ছেমতো SQL চলবে না।
 */
@Slf4j
@Component
public class DatabaseBackupService {

    public static final String FORMAT_MARKER = "SMS_FULL_BACKUP_V1";

    /** এক INSERT-এ সর্বোচ্চ কত row (statement খুব বড় হলে MySQL এর limit-এ আটকায়)। */
    private static final int ROWS_PER_INSERT = 100;

    /** restore-এ শুধু এই ধরনের statement অনুমোদিত। */
    private static final Set<String> ALLOWED_PREFIXES = Set.of(
            "DROP TABLE IF EXISTS ",
            "CREATE TABLE ",
            "INSERT INTO ",
            "SET FOREIGN_KEY_CHECKS=");

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;
    private final BackupEncryptionService encryptionService;
    private final Path backupDir;

    public DatabaseBackupService(
            DataSource dataSource,
            JdbcTemplate jdbcTemplate,
            BackupEncryptionService encryptionService,
            @Value("${app.backup.dir:./backups}") String backupDirectory) {
        this.dataSource = dataSource;
        this.jdbcTemplate = jdbcTemplate;
        this.encryptionService = encryptionService;
        this.backupDir = Paths.get(backupDirectory).toAbsolutePath().normalize();
    }

    /** ডাম্প ফাইলের সারসংক্ষেপ। */
    public record DumpResult(Path file, long bytes, int tableCount) {
    }

    /** ফাইল পড়ে যা পাওয়া গেল (dry-run-এর ফল)। */
    public record ParsedDump(int tableCount, int insertStatements) {
    }

    /** ফরম্যাট বা অনুমতি সংক্রান্ত সমস্যা — ব্যবহারকারীকে দেখানোর মতো বার্তা সহ। */
    public static class RestoreException extends RuntimeException {
        public RestoreException(String message) {
            super(message);
        }
    }

    /** সব base table-এর পূর্ণ SQL ডাম্প লেখে। */
    public DumpResult dumpTo(Path target) throws IOException {
        Path absolute = target.toAbsolutePath().normalize();
        Files.createDirectories(absolute.getParent());
        List<String> tables = listTables();

        try (BufferedWriter writer = Files.newBufferedWriter(absolute, StandardCharsets.UTF_8)) {
            writer.write("-- " + FORMAT_MARKER + "\n");
            writer.write("-- generated " + Instant.now() + "\n");
            writer.write("SET FOREIGN_KEY_CHECKS=0;\n");
            for (int i = 0; i < tables.size(); i++) {
                writeTable(writer, tables.get(i));
            }
            writer.write("SET FOREIGN_KEY_CHECKS=1;\n");
        }

        return new DumpResult(absolute, Files.size(absolute), tables.size());
    }

    /** রিস্টোরের আগে বর্তমান অবস্থার নিরাপত্তা কপি — ডিস্কে encrypted অবস্থায় রাখা হয় (OPS-02)। */
    public DumpResult safetyCopy() throws IOException {
        String name = "pre-restore-" + STAMP.format(LocalDateTime.now()) + ".sql";
        Path plain = Files.createTempFile("sms-safety-", ".sql");
        try {
            DumpResult dump = dumpTo(plain);
            Path target = backupDir.resolve(name + ".enc");
            Files.createDirectories(backupDir);
            encryptionService.encryptTo(plain, target);
            return new DumpResult(target, Files.size(target), dump.tableCount());
        } finally {
            Files.deleteIfExists(plain);
        }
    }

    /** ফাইল যাচাই করে (DB ছোঁয় না)। ভুল ফরম্যাট হলে {@link RestoreException}। */
    /** OPS-03: scheduled backup ও safety copy একই ফোল্ডার ব্যবহার করে। */
    public Path backupDirectory() {
        return backupDir;
    }

    /** ফাইল যাচাই করে (DB ছোঁয় না)। ভুল বা অননুমোদিত statement হলে {@link RestoreException}। */
    public ParsedDump parse(Path sqlFile) throws IOException {
        return readDump(sqlFile).summary();
    }

    /** যাচাই করা ডাম্প আসল DB-তে চালায়। ব্যর্থ হলে কিছু table অসম্পূর্ণ থাকতে পারে — safety copy রাখুন। */
    public ParsedDump restore(Path sqlFile) throws IOException {
        Dump dump = readDump(sqlFile);

        try (Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement()) {
            try {
                for (int i = 0; i < dump.statements().size(); i++) {
                    statement.execute(dump.statements().get(i));
                }
            } catch (SQLException e) {
                throw new RestoreException("রিস্টোর ব্যর্থ: " + e.getMessage()
                        + " — safety copy থেকে ফেরানো যাবে");
            } finally {
                // কানেকশন pool-এ ফেরার আগে FK check আবার চালু করা (ব্যর্থ হলেও)।
                try {
                    statement.execute("SET FOREIGN_KEY_CHECKS=1");
                } catch (SQLException ignored) {
                    // best effort
                }
            }

            // DB-01: ডাম্পে প্রতি table-এ DROP + CREATE TABLE থাকে, তাই audit_logs-এর
            // append-only trigger হারায় — restore শেষে আবার বসাই।
            try {
                AuditLogGuard.ensure(connection);
            } catch (SQLException guardError) {
                log.warn("DB-01: restore-এর পরে audit_logs guard বসানো যায়নি: {}", guardError.getMessage());
            }
        } catch (SQLException e) {
            throw new RestoreException("ডাটাবেসে সংযোগ করা যায়নি: " + e.getMessage());
        }
        return dump.summary();
    }

    private record Dump(List<String> statements, int tableCount, int insertStatements) {
        ParsedDump summary() {
            return new ParsedDump(tableCount, insertStatements);
        }
    }

    /** ফাইল একবারই পড়ে statement-এ ভাঙে এবং একই সময়ে whitelist যাচাই করে। */
    private Dump readDump(Path sqlFile) throws IOException {
        List<String> statements = new ArrayList<>();
        int tables = 0;
        int inserts = 0;

        try (BufferedReader reader = Files.newBufferedReader(sqlFile, StandardCharsets.UTF_8)) {
            StringBuilder current = new StringBuilder();
            int lineNumber = 0;
            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                String trimmed = line.trim();
                if (current.isEmpty() && (trimmed.isEmpty() || trimmed.startsWith("--"))) {
                    continue;
                }
                current.append(line).append('\n');
                if (!trimmed.endsWith(";")) {
                    continue;
                }

                String statement = current.toString().trim();
                current.setLength(0);
                statement = statement.substring(0, statement.length() - 1).trim();
                if (statement.isEmpty()) {
                    continue;
                }

                String upper = statement.toUpperCase(Locale.ROOT);
                if (!isAllowed(upper)) {
                    throw new RestoreException("লাইন " + lineNumber
                            + ": এই ধরনের SQL অনুমোদিত নয়: " + preview(statement));
                }
                statements.add(statement);
                if (upper.startsWith("CREATE TABLE ")) {
                    tables++;
                } else if (upper.startsWith("INSERT INTO ")) {
                    inserts++;
                }
            }
        }

        if (tables == 0) {
            throw new RestoreException("ফাইলে কোনো CREATE TABLE পাওয়া যায়নি — এটি এই সিস্টেমের ব্যাকআপ নয়");
        }
        return new Dump(List.copyOf(statements), tables, inserts);
    }

    private static boolean isAllowed(String upperStatement) {
        for (String prefix : ALLOWED_PREFIXES) {
            if (upperStatement.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private List<String> listTables() {
        return jdbcTemplate.query(
                "SHOW FULL TABLES WHERE Table_type = 'BASE TABLE'",
                (rs, rowNum) -> rs.getString(1));
    }

    private void writeTable(BufferedWriter writer, String table) throws IOException {
        String create = jdbcTemplate.queryForObject(
                "SHOW CREATE TABLE `" + table + "`", (rs, rowNum) -> rs.getString(2));
        writer.write("DROP TABLE IF EXISTS `" + table + "`;\n");
        writer.write(create == null ? "" : create.trim());
        writer.write(";\n");

        List<String> columns = jdbcTemplate.query(
                "SELECT * FROM `" + table + "` LIMIT 0", rs -> {
                    ResultSetMetaData meta = rs.getMetaData();
                    List<String> names = new ArrayList<>();
                    for (int i = 1; i <= meta.getColumnCount(); i++) {
                        names.add(meta.getColumnLabel(i));
                    }
                    return names;
                });
        if (columns == null || columns.isEmpty()) {
            return;
        }

        StringBuilder insertPrefix = new StringBuilder("INSERT INTO `").append(table).append("` (");
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                insertPrefix.append(", ");
            }
            insertPrefix.append('`').append(columns.get(i)).append('`');
        }
        insertPrefix.append(") VALUES ");

        try {
            jdbcTemplate.query("SELECT * FROM `" + table + "`", rs -> {
                try {
                    writeRows(writer, insertPrefix, rs);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
                return null;
            });
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
    }

    private static void writeRows(Writer writer, StringBuilder insertPrefix, java.sql.ResultSet rs)
            throws SQLException, IOException {
        ResultSetMetaData meta = rs.getMetaData();
        int columnCount = meta.getColumnCount();
        int rowIndex = 0;

        while (rs.next()) {
            if (rowIndex % ROWS_PER_INSERT == 0) {
                if (rowIndex > 0) {
                    writer.write(";\n");
                }
                writer.write(insertPrefix.toString());
                writer.write('(');
            } else {
                writer.write(",(");
            }
            for (int column = 1; column <= columnCount; column++) {
                if (column > 1) {
                    writer.write(", ");
                }
                writeValue(writer, rs.getObject(column));
            }
            writer.write(')');
            rowIndex++;
        }
        if (rowIndex > 0) {
            writer.write(";\n");
        }
    }

    private static void writeValue(Writer writer, Object value) throws IOException {
        if (value == null) {
            writer.write("NULL");
            return;
        }
        if (value instanceof byte[] bytes) {
            writer.write("X'");
            for (int i = 0; i < bytes.length; i++) {
                writer.write(Character.forDigit((bytes[i] >> 4) & 0xF, 16));
                writer.write(Character.forDigit(bytes[i] & 0xF, 16));
            }
            writer.write('\'');
            return;
        }
        if (value instanceof Number || value instanceof Boolean) {
            writer.write(String.valueOf(value));
            return;
        }
        writer.write('\'');
        writer.write(escapeString(String.valueOf(value)));
        writer.write('\'');
    }

    /** MySQL string literal-এর জন্য নিরাপদ রূপ (quote, backslash, newline, NUL ইত্যাদি)। */
    static String escapeString(String value) {
        StringBuilder out = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\' -> out.append("\\\\");
                case '\'' -> out.append("\\'");
                case '"' -> out.append("\\\"");
                case '\0' -> out.append("\\0");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '\u001A' -> out.append("\\Z");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    private static String preview(String statement) {
        String oneLine = statement.replace('\n', ' ').trim();
        return oneLine.length() <= 80 ? oneLine : oneLine.substring(0, 80) + "…";
    }
}
