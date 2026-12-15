package com.eventsphere.eventsphere.common.service;

import com.eventsphere.eventsphere.common.dto.PlatformSettingResponse;
import com.eventsphere.eventsphere.common.entity.PlatformSetting;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.common.repository.PlatformSettingRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class PlatformSettingService {

    private final PlatformSettingRepository settingRepository;
    private final UserRepository userRepository;

    public PlatformSettingService(PlatformSettingRepository settingRepository, UserRepository userRepository) {
        this.settingRepository = settingRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<PlatformSettingResponse> listAll() {
        return settingRepository.findAll(Sort.by(Sort.Direction.ASC, "settingKey")).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public PlatformSettingResponse updateSetting(UUID adminUserId, String key, String rawValue) {
        PlatformSetting setting = settingRepository.findBySettingKey(key)
                .orElseThrow(() -> new ResourceNotFoundException("Setting not found: " + key));

        String value = validateValue(key, rawValue.trim());
        User admin = userRepository.findById(adminUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found"));

        setting.setSettingValue(value);
        setting.setUpdatedBy(admin);
        return toResponse(settingRepository.save(setting));
    }

    private String validateValue(String key, String value) {
        switch (key) {
            case "platform.fee.bps" -> {
                int bps = parseInt(value, "platform.fee.bps must be an integer");
                if (bps < 0 || bps > 5000) {
                    throw new BadRequestException("platform.fee.bps must be between 0 and 5000");
                }
            }
            case "booking.reservation.ttl.minutes" -> {
                int mins = parseInt(value, "booking.reservation.ttl.minutes must be an integer");
                if (mins < 1 || mins > 1440) {
                    throw new BadRequestException("booking.reservation.ttl.minutes must be between 1 and 1440");
                }
            }
            case "organizer.auto_approve" -> {
                if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
                    throw new BadRequestException("organizer.auto_approve must be true or false");
                }
                return value.toLowerCase();
            }
            case "platform.default.currency" -> {
                if (!value.matches("^[A-Z]{3}$")) {
                    throw new BadRequestException("platform.default.currency must be a 3-letter ISO-4217 code");
                }
            }
            default -> {
                // Allow custom settings to store bounded non-blank strings
            }
        }
        return value;
    }

    private int parseInt(String value, String errorMessage) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            throw new BadRequestException(errorMessage);
        }
    }

    private PlatformSettingResponse toResponse(PlatformSetting s) {
        return new PlatformSettingResponse(
                s.getId(),
                s.getSettingKey(),
                s.getSettingValue(),
                s.getDescription(),
                s.getUpdatedAt()
        );
    }
}
