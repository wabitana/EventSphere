package com.eventsphere.eventsphere.db;

import com.eventsphere.eventsphere.category.repository.CategoryRepository;
import com.eventsphere.eventsphere.common.repository.PlatformSettingRepository;
import com.eventsphere.eventsphere.config.JpaAuditingConfig;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.entity.UserStatus;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(JpaAuditingConfig.class)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class PostgresSchemaRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private PlatformSettingRepository platformSettingRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void flywaySeedDataAndJpaAuditingWorkOnPostgres() {
        assertThat(categoryRepository.findByActiveTrueOrderByNameAsc()).hasSize(6);
        assertThat(platformSettingRepository.findBySettingKey("platform.fee.bps"))
                .isPresent()
                .get()
                .extracting(s -> s.getSettingValue())
                .isEqualTo("500");

        User user = new User();
        user.setEmail("attendee@eventsphere.test");
        user.setPasswordHash("$2a$12$examplehashplaceholder000000000000000000000000000000");
        user.setFullName("Test Attendee");
        user.setRole(UserRole.ATTENDEE);
        user.setStatus(UserStatus.ACTIVE);

        User saved = userRepository.saveAndFlush(user);
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getVersion()).isZero();
    }
}
