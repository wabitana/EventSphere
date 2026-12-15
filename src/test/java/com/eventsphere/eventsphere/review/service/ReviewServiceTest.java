package com.eventsphere.eventsphere.review.service;

import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.review.dto.CreateReviewRequest;
import com.eventsphere.eventsphere.review.dto.ReviewResponse;
import com.eventsphere.eventsphere.review.entity.Review;
import com.eventsphere.eventsphere.review.repository.ReviewRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock
    private ReviewRepository reviewRepository;
    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private EventService eventService;
    @Mock
    private UserRepository userRepository;

    private ReviewService reviewService;
    private Event event;
    private User attendee;

    @BeforeEach
    void setUp() {
        reviewService = new ReviewService(reviewRepository, bookingRepository, eventService, userRepository);
        event = new Event();
        event.setId(UUID.randomUUID());
        event.setTitle("Tech Summit");

        attendee = new User();
        attendee.setId(UUID.randomUUID());
        attendee.setFullName("Jane");
    }

    @Test
    void allowsConfirmedAttendeeOnceAndBlocksUnconfirmedOrDuplicateReviews() {
        CreateReviewRequest req = new CreateReviewRequest(event.getId(), 5, "Great event!");
        when(eventService.loadEvent(event.getId())).thenReturn(event);

        when(bookingRepository.existsByAttendeeIdAndEventIdAndStatus(attendee.getId(), event.getId(), BookingStatus.CONFIRMED))
                .thenReturn(false);
        assertThatThrownBy(() -> reviewService.submitReview(attendee.getId(), req))
                .isInstanceOf(ForbiddenException.class);

        when(bookingRepository.existsByAttendeeIdAndEventIdAndStatus(attendee.getId(), event.getId(), BookingStatus.CONFIRMED))
                .thenReturn(true);
        when(reviewRepository.findByEventIdAndAttendeeId(event.getId(), attendee.getId()))
                .thenReturn(Optional.of(new Review()));
        assertThatThrownBy(() -> reviewService.submitReview(attendee.getId(), req))
                .isInstanceOf(ConflictException.class);

        when(reviewRepository.findByEventIdAndAttendeeId(event.getId(), attendee.getId())).thenReturn(Optional.empty());
        when(userRepository.findById(attendee.getId())).thenReturn(Optional.of(attendee));
        when(reviewRepository.save(any(Review.class))).thenAnswer(inv -> {
            Review r = inv.getArgument(0);
            r.setId(UUID.randomUUID());
            return r;
        });

        ReviewResponse created = reviewService.submitReview(attendee.getId(), req);
        assertThat(created.rating()).isEqualTo(5);
        assertThat(created.attendeeName()).isEqualTo("Jane");
    }
}
