package com.eventsphere.eventsphere.media.repository;

import com.eventsphere.eventsphere.media.entity.UploadedMedia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface UploadedMediaRepository extends JpaRepository<UploadedMedia, UUID> {
}
