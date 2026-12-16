package com.eventsphere.eventsphere.bookmark.dto;

import java.util.UUID;

public record BookmarkStatusResponse(
        UUID eventId,
        boolean bookmarked,
        long totalBookmarks
) {
}
