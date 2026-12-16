package com.eventsphere.eventsphere.media.dto;

import java.util.UUID;

public record MediaUploadResponse(
        UUID id,
        String url,
        String filename,
        String contentType,
        long sizeBytes
) {
}
