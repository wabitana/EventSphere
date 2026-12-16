package com.eventsphere.eventsphere.db;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies parity between JPA entity mappings and Flyway SQL DDL in V2__create_core_schema.sql.
 */
class SchemaMigrationIntegrityTest {

    private static final Path MIGRATION_DIR = Path.of("src/main/resources/db/migration");

    @Test
    void allJpaEntitiesAndColumnsMatchFlywaySchema() throws IOException, ClassNotFoundException {
        StringBuilder sqlBuilder = new StringBuilder();
        try (var stream = Files.list(MIGRATION_DIR)) {
            for (Path path : stream.filter(p -> p.getFileName().toString().endsWith(".sql")).sorted().toList()) {
                sqlBuilder.append(Files.readString(path)).append('\n');
            }
        }
        String sql = sqlBuilder.toString();

        Set<String> sqlTables = new HashSet<>();
        Matcher tableMatcher = Pattern.compile("CREATE TABLE\\s+([a-z_]+)\\s*\\(", Pattern.CASE_INSENSITIVE).matcher(sql);
        while (tableMatcher.find()) {
            sqlTables.add(tableMatcher.group(1));
        }

        assertThat(sqlTables).containsExactlyInAnyOrder(
                "users",
                "organizer_profiles",
                "refresh_tokens",
                "auth_action_tokens",
                "categories",
                "venues",
                "events",
                "ticket_types",
                "bookings",
                "booking_items",
                "idempotency_records",
                "payments",
                "payment_transactions",
                "payment_webhook_events",
                "issued_tickets",
                "event_staff_assignments",
                "checkin_logs",
                "reviews",
                "notifications",
                "platform_settings",
                "event_bookmarks",
                "event_waitlist_entries",
                "promo_codes",
                "organizer_follows",
                "event_sessions",
                "event_faqs",
                "event_announcements",
                "ticket_transfers",
                "auth_two_factor_challenges",
                "user_account_settings",
                "contact_messages",
                "uploaded_media",
                "email_broadcasts",
                "event_expenses",
                "event_likes",
                "event_comments",
                "event_shares",
                "chat_conversations",
                "chat_messages",
                "event_sponsors",
                "event_polls",
                "event_poll_options",
                "event_poll_votes",
                "event_resources",
                "organizer_payout_requests",
                "event_networking_profiles",
                "audit_logs"
        );

        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Entity.class));

        Set<BeanDefinition> candidates = scanner.findCandidateComponents("com.eventsphere.eventsphere");
        assertThat(candidates).hasSize(47);

        for (BeanDefinition bd : candidates) {
            Class<?> entityClass = Class.forName(bd.getBeanClassName());
            Table tableAnn = entityClass.getAnnotation(Table.class);
            assertThat(tableAnn)
                    .as("Entity %s must declare @Table", entityClass.getSimpleName())
                    .isNotNull();
            assertThat(sqlTables)
                    .as("Table %s for entity %s must exist in V2 migration", tableAnn.name(), entityClass.getSimpleName())
                    .contains(tableAnn.name());

            for (Field field : entityClass.getDeclaredFields()) {
                Column col = field.getAnnotation(Column.class);
                if (col != null && !col.name().isBlank()) {
                    assertThat(sql)
                            .as("Column %s on %s.%s must exist in V2 migration", col.name(), entityClass.getSimpleName(), field.getName())
                            .contains(col.name());
                }
                JoinColumn joinCol = field.getAnnotation(JoinColumn.class);
                if (joinCol != null && !joinCol.name().isBlank()) {
                    assertThat(sql)
                            .as("JoinColumn %s on %s.%s must exist in V2 migration", joinCol.name(), entityClass.getSimpleName(), field.getName())
                            .contains(joinCol.name());
                }
            }
        }
    }
}
