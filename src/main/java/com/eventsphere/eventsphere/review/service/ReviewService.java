package com.eventsphere.eventsphere.review.service;

import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.review.dto.CreateReviewRequest;
import com.eventsphere.eventsphere.review.dto.ReviewResponse;
import com.eventsphere.eventsphere.review.entity.Review;
import com.eventsphere.eventsphere.review.repository.ReviewRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Manages verified attendee reviews for published events.
 */
@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final BookingRepository bookingRepository;
    private final EventService eventService;
    private final UserRepository userRepository;

    public ReviewService(
            ReviewRepository reviewRepository,
            BookingRepository bookingRepository,
            EventService eventService,
            UserRepository userRepository
    ) {
        this.reviewRepository = reviewRepository;
        this.bookingRepository = bookingRepository;
        this.eventService = eventService;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public PagedResponse<ReviewResponse> listEventReviews(UUID eventId, Pageable pageable) {
        Event event = eventService.loadEvent(eventId);
        if (event.getStatus() != EventStatus.PUBLISHED && event.getStatus() != EventStatus.COMPLETED) {
            throw new ResourceNotFoundException("Event not found");
        }
        Page<Review> page = reviewRepository.findByEventIdOrderByCreatedAtDesc(eventId, pageable);
        return PagedResponse.from(page.map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public PagedResponse<ReviewResponse> listMyReviews(UUID attendeeId, Pageable pageable) {
        Page<Review> page = reviewRepository.findByAttendeeIdOrderByCreatedAtDesc(attendeeId, pageable);
        return PagedResponse.from(page.map(this::toResponse));
    }

    @Transactional
    public ReviewResponse submitReview(UUID attendeeId, CreateReviewRequest request) {
        Event event = eventService.loadEvent(request.eventId());
        if (!bookingRepository.existsByAttendeeIdAndEventIdAndStatus(attendeeId, event.getId(), BookingStatus.CONFIRMED)) {
            throw new ForbiddenException("Only attendees with a confirmed booking can review this event");
        }
        if (reviewRepository.findByEventIdAndAttendeeId(event.getId(), attendeeId).isPresent()) {
            throw new ConflictException("You have already submitted a review for this event");
        }

        User attendee = userRepository.findById(attendeeId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Review review = new Review();
        review.setEvent(event);
        review.setAttendee(attendee);
        review.setRating(request.rating());
        review.setComment(trimToNull(request.comment()));

        return toResponse(reviewRepository.save(review));
    }

    private ReviewResponse toResponse(Review review) {
        return new ReviewResponse(
                review.getId(),
                review.getEvent().getId(),
                review.getEvent().getTitle(),
                review.getAttendee().getId(),
                review.getAttendee().getFullName(),
                review.getRating(),
                review.getComment(),
                review.getCreatedAt()
        );
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
