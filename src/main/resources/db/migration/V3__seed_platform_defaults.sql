-- =============================================================================
-- EventSphere Default Reference Settings & Starter Categories
-- =============================================================================

INSERT INTO platform_settings (setting_key, setting_value, description)
VALUES
    ('platform.fee.bps', '500', 'Platform service fee in basis points (500 = 5.00%)'),
    ('booking.reservation.ttl.minutes', '15', 'Temporary ticket reservation expiration window in minutes'),
    ('platform.default.currency', 'ETB', 'Default ISO-4217 currency code'),
    ('organizer.auto_approve', 'false', 'Whether new organizer registrations require manual Super Admin approval')
ON CONFLICT (setting_key) DO NOTHING;

INSERT INTO categories (name, slug, description, icon_name, active)
VALUES
    ('Technology & Innovation', 'technology-innovation', 'Conferences, hackathons, developer meetups, and tech summits', 'cpu', TRUE),
    ('Music & Concerts', 'music-concerts', 'Live music performances, festivals, and cultural concerts', 'music', TRUE),
    ('Business & Networking', 'business-networking', 'Startup pitches, executive summits, and industry mixers', 'briefcase', TRUE),
    ('Arts & Culture', 'arts-culture', 'Exhibitions, theater, film screenings, and cultural showcases', 'palette', TRUE),
    ('Education & Workshops', 'education-workshops', 'Bootcamps, seminars, training sessions, and lectures', 'graduation-cap', TRUE),
    ('Sports & Wellness', 'sports-wellness', 'Marathons, tournaments, yoga retreats, and fitness expos', 'trophy', TRUE)
ON CONFLICT (slug) DO NOTHING;
