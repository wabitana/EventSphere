package com.eventsphere.eventsphere.common.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PlatformSettingResponse;
import com.eventsphere.eventsphere.common.dto.UpdatePlatformSettingRequest;
import com.eventsphere.eventsphere.common.service.PlatformSettingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/settings")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Tag(name = "Admin Settings", description = "Super Admin platform runtime configuration")
public class AdminSettingsController {

    private final PlatformSettingService settingService;

    public AdminSettingsController(PlatformSettingService settingService) {
        this.settingService = settingService;
    }

    @GetMapping
    @Operation(summary = "List all platform settings")
    public ResponseEntity<ApiResponse<List<PlatformSettingResponse>>> listAll() {
        return ResponseEntity.ok(ApiResponse.ok(settingService.listAll()));
    }

    @PutMapping("/{key}")
    @Operation(summary = "Update a platform setting value")
    public ResponseEntity<ApiResponse<PlatformSettingResponse>> updateSetting(
            @PathVariable String key,
            @Valid @RequestBody UpdatePlatformSettingRequest request
    ) {
        PlatformSettingResponse updated = settingService.updateSetting(
                SecurityUtils.currentUserId(),
                key,
                request.value()
        );
        return ResponseEntity.ok(ApiResponse.ok("Setting updated", updated));
    }
}
