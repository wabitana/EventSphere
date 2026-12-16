package com.eventsphere.eventsphere.media.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.media.dto.MediaUploadResponse;
import com.eventsphere.eventsphere.media.entity.UploadedMedia;
import com.eventsphere.eventsphere.media.service.MediaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/v1/uploads")
@Tag(name = "Media Uploads", description = "Image upload and public image serving")
public class MediaController {

    private final MediaService mediaService;

    public MediaController(MediaService mediaService) {
        this.mediaService = mediaService;
    }

    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload an event cover or profile image (PNG, JPEG, WEBP, GIF up to 5MB)")
    public ResponseEntity<ApiResponse<MediaUploadResponse>> uploadImage(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Image uploaded successfully",
                mediaService.storeImage(SecurityUtils.currentUserId(), file)
        ));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Serve an uploaded image asset")
    public ResponseEntity<byte[]> getImage(@PathVariable UUID id) {
        UploadedMedia media = mediaService.loadMedia(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(media.getContentType()))
                .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS).cachePublic())
                .body(media.getData());
    }
}
