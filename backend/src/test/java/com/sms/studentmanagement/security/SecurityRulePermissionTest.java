package com.sms.studentmanagement.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * SEC-05 regression guard: `@PreAuthorize`-এ ব্যবহৃত প্রতিটি permission code
 * DB-র `permissions.code`-এর সঙ্গে হুবহু মিলতে হবে। আগে কোডে `PERM_STUDENT_MANAGE`
 * লেখা ছিল, DB-তে ছিল `STUDENT_MANAGE` — তাই শর্তটা কখনো সত্য হতো না।
 */
class SecurityRulePermissionTest {

    private static final Pattern ANNOTATION_CODE = Pattern.compile("hasAuthority\\('([^']+)'\\)");
    private static final Pattern SEEDED_CODE = Pattern.compile("\\('([^']+)',\\s*'([A-Z_]+)',\\s*'[A-Z]+',");

    @Test
    void everyPreAuthorizePermissionExistsInDatabaseSeed() throws IOException {
        Set<String> seeded = seededPermissionCodes();
        assertFalse(seeded.isEmpty(), "V19 migration-এ কোনো permission code পাওয়া যায়নি");

        List<String> violations = new ArrayList<>();
        List<Path> controllers = controllerFiles();
        assertFalse(controllers.isEmpty(), "কোনো controller ফাইল পাওয়া যায়নি");

        for (int i = 0; i < controllers.size(); i++) {
            Path file = controllers.get(i);
            Matcher matcher = ANNOTATION_CODE.matcher(Files.readString(file));
            while (matcher.find()) {
                String code = matcher.group(1);
                if (!seeded.contains(code)) {
                    violations.add(file.getFileName() + " → " + code);
                }
            }
        }

        assertTrue(violations.isEmpty(),
                "DB-তে নেই এমন permission code: " + violations);
    }

    private Set<String> seededPermissionCodes() throws IOException {
        String sql = Files.readString(
                Path.of("src/main/resources/db/migration/V19__create_permissions_and_rbac.sql"));
        Set<String> codes = new HashSet<>();
        Matcher matcher = SEEDED_CODE.matcher(sql);
        while (matcher.find()) {
            codes.add(matcher.group(2));
        }
        return codes;
    }

    private List<Path> controllerFiles() throws IOException {
        List<Path> files = new ArrayList<>();
        try (Stream<Path> stream = Files.walk(Path.of("src/main/java"))) {
            stream.filter(path -> path.toString().endsWith("Controller.java"))
                    .forEach(files::add);
        }
        return files;
    }
}
