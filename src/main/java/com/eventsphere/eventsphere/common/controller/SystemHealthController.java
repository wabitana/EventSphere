package com.eventsphere.eventsphere.common.controller;

import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.HealthStatusResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;

/**
 * Public system health endpoint verifying application availability and PostgreSQL connectivity.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/health")
@Tag(name = "System", description = "System health and readiness endpoints")
public class SystemHealthController {

    private final DataSource dataSource;

    public SystemHealthController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping
    @Operation(summary = "Check API and PostgreSQL health")
    public ResponseEntity<ApiResponse<HealthStatusResponse>> health() {
        boolean dbHealthy = checkDatabase();
        HealthStatusResponse payload = new HealthStatusResponse(
                dbHealthy ? "UP" : "DEGRADED",
                dbHealthy ? "UP" : "DOWN",
                Instant.now()
        );

        if (!dbHealthy) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(new ApiResponse<>(false, "Database connectivity check failed", payload, Instant.now()));
        }

        return ResponseEntity.ok(ApiResponse.ok("Service is healthy", payload));
    }

    private boolean checkDatabase() {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT 1");
             ResultSet resultSet = statement.executeQuery()) {
            return resultSet.next() && resultSet.getInt(1) == 1;
        } catch (SQLException ex) {
            log.warn("Database health probe failed: {}", ex.getMessage());
            return false;
        }
    }
}
