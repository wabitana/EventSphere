-- Phase 5: Explicit admin approval flag so organizers can publish only admin-approved events
-- while preserving the 6 core EventStatus lifecycle values.
ALTER TABLE events
    ADD COLUMN admin_approved BOOLEAN NOT NULL DEFAULT FALSE;
