package com.eventsphere.eventsphere.auth.entity;

/**
 * Single-use security action token types stored hashed in {@code auth_action_tokens}.
 */
public enum AuthActionTokenType {
    EMAIL_VERIFICATION,
    PASSWORD_RESET
}
