package com.eventsphere.eventsphere.user.repository;

import com.eventsphere.eventsphere.user.entity.UserAccountSettings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserAccountSettingsRepository extends JpaRepository<UserAccountSettings, UUID> {

    Optional<UserAccountSettings> findByUserId(UUID userId);
}
