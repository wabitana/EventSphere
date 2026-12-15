package com.eventsphere.eventsphere.review.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.review.dto.CreateReviewRequest;
import com.eventsphere.eventsphere.review.dto.ReviewResponse;
import com.eventsphere.eventsphere.review.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reviews")
@Tag(name = "Reviews", description = "Event ratings and verified attendee reviews")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/event/{eventId}")
    @Operation(summary = "List reviews for a published event")
    public ResponseEntity<ApiResponse<PagedResponse<ReviewResponse>>> eventReviews(
            @PathVariable UUID eventId,
            @PageableDefault(size = 10) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(reviewService.listEventReviews(eventId, pageable)));
    }

    @GetMapping("/me")
    @Operation(summary = "List reviews authored by the authenticated attendee")
    public ResponseEntity<ApiResponse<PagedResponse<ReviewResponse>>> myReviews(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                reviewService.listMyReviews(SecurityUtils.currentUserId(), pageable)
        ));
    }

    @PostMapping
    @Operation(summary = "Submit a review for an event with a confirmed booking")
    public ResponseEntity<ApiResponse<ReviewResponse>> submitReview(@Valid @RequestBody CreateReviewRequest request) {
        ReviewResponse created = reviewService.submitReview(SecurityUtils.currentUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Review submitted", created));
    }
}
