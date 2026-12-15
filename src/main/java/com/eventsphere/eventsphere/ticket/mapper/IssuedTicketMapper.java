package com.eventsphere.eventsphere.ticket.mapper;

import com.eventsphere.eventsphere.ticket.dto.IssuedTicketResponse;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicket;
import org.springframework.stereotype.Component;

@Component
public class IssuedTicketMapper {

    public IssuedTicketResponse toResponse(IssuedTicket ticket) {
        return new IssuedTicketResponse(
                ticket.getId(),
                ticket.getBooking().getId(),
                ticket.getBooking().getBookingReference(),
                ticket.getEvent().getId(),
                ticket.getEvent().getTitle(),
                ticket.getEvent().getStartAt(),
                ticket.getEvent().getTimezone(),
                ticket.getEvent().getVenue().getName(),
                ticket.getEvent().getVenue().getCity(),
                ticket.getTicketType().getId(),
                ticket.getTicketType().getName(),
                ticket.getAttendee().getId(),
                ticket.getAttendee().getFullName(),
                ticket.getTicketSerial(),
                ticket.getQrPayload(),
                ticket.getStatus(),
                ticket.getIssuedAt(),
                ticket.getCheckedInAt()
        );
    }
}
