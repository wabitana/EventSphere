package com.eventsphere.eventsphere.media.service;

import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.media.dto.MediaUploadResponse;
import com.eventsphere.eventsphere.media.entity.UploadedMedia;
import com.eventsphere.eventsphere.media.repository.UploadedMediaRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;

/**
 * Validates and persists uploaded event/avatar images in PostgreSQL so media survives container restarts.
 */
@Service
public class MediaService {

    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_MIME = Set.of(
            "image/png",
            "image/jpeg",
            "image/jpg",
            "image/webp",
            "image/gif"
    );

    private final UploadedMediaRepository mediaRepository;
    private final UserRepository userRepository;

    public MediaService(UploadedMediaRepository mediaRepository, UserRepository userRepository) {
        this.mediaRepository = mediaRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public MediaUploadResponse storeImage(UUID uploaderId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Image file must not be empty");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException("Image size must not exceed 5 MB");
        }

        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";
        if (!ALLOWED_MIME.contains(contentType)) {
            throw new BadRequestException("Only PNG, JPEG, WEBP, or GIF images are allowed");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("Unable to read uploaded image");
        }

        if (!hasValidImageSignature(bytes)) {
            throw new BadRequestException("Uploaded file content does not match a valid image signature");
        }

        User uploader = userRepository.findById(uploaderId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "upload.png";
        String safeName = originalName.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (safeName.length() > 200) {
            safeName = safeName.substring(0, 200);
        }

        UploadedMedia media = new UploadedMedia();
        media.setUploader(uploader);
        media.setOriginalFilename(safeName);
        media.setContentType("image/jpg".equals(contentType) ? "image/jpeg" : contentType);
        media.setSizeBytes(bytes.length);
        media.setData(bytes);
        UploadedMedia saved = mediaRepository.save(media);

        return new MediaUploadResponse(
                saved.getId(),
                "/api/v1/uploads/" + saved.getId(),
                saved.getOriginalFilename(),
                saved.getContentType(),
                saved.getSizeBytes()
        );
    }

    @Transactional(readOnly = true)
    public UploadedMedia loadMedia(UUID mediaId) {
        return mediaRepository.findById(mediaId)
                .orElseThrow(() -> new ResourceNotFoundException("Image not found"));
    }

    private boolean hasValidImageSignature(byte[] b) {
        if (b.length < 12) return false;
        // PNG
        if ((b[0] & 0xFF) == 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47) return true;
        // JPEG
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return true;
        // GIF
        if (b[0] == 'G' && b[1] == 'I' && b[2] == 'F') return true;
        // WEBP (RIFF....WEBP)
        return b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
    }
}
