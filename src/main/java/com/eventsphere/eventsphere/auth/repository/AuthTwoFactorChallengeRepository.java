package com.eventsphere.eventsphere.auth.repository;

import com.eventsphere.eventsphere.auth.entity.AuthTwoFactorChallenge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AuthTwoFactorChallengeRepository extends JpaRepository<AuthTwoFactorChallenge, UUID> {

    Optional<AuthTwoFactorChallenge> findByChallengeTokenHash(String challengeTokenHash);
}
