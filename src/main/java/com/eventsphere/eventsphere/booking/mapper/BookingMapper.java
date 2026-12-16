package com.eventsphere.eventsphere.booking.mapper;

import com.eventsphere.eventsphere.booking.dto.BookingDetailResponse;
import com.eventsphere.eventsphere.booking.dto.BookingItemResponse;
import com.eventsphere.eventsphere.booking.dto.BookingSummaryResponse;
import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.entity.BookingItem;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class BookingMapper {

    public BookingSummaryResponse toSummary(Booking booking) {
        return new BookingSummaryResponse(
                booking.getId(),
                booking.getBookingReference(),
                booking.getEvent().getId(),
                booking.getEvent().getTitle(),
                booking.getEvent().getStartAt(),
                booking.getStatus(),
                booking.getGrossAmount(),
                booking.getPlatformFeeAmount(),
                booking.getNetAmount(),
                booking.getCurrency(),
                booking.getExpiresAt(),
                booking.getConfirmedAt(),
                booking.getCreatedAt()
        );
    }

    public BookingDetailResponse toDetail(Booking booking) {
        List<BookingItemResponse> itemResponses = booking.getItems().stream()
                .map(this::toItemResponse)
                .toList();

        return new BookingDetailResponse(
                booking.getId(),
                booking.getBookingReference(),
                booking.getAttendee().getId(),
                booking.getAttendee().getEmail(),
                booking.getAttendee().getFullName(),
                booking.getEvent().getId(),
                booking.getEvent().getTitle(),
                booking.getEvent().getSlug(),
                booking.getEvent().getStartAt(),
                booking.getEvent().getTimezone(),
                booking.getStatus(),
                booking.getGrossAmount(),
                booking.getPlatformFeeAmount(),
                booking.getNetAmount(),
                booking.getPromoCode(),
                booking.getDiscountAmount(),
                booking.getCurrency(),
                booking.getExpiresAt(),
                booking.getConfirmedAt(),
                booking.getCancelledAt(),
                booking.getCancellationReason(),
                itemResponses,
                booking.getCreatedAt()
        );
    }

    private BookingItemResponse toItemResponse(BookingItem item) {
        return new BookingItemResponse(
                item.getId(),
                item.getTicketType().getId(),
                item.getTicketType().getName(),
                item.getQuantity(),
                item.getUnitPrice(),
                item.getSubtotal(),
                item.getCurrency()
        );
    }
}
