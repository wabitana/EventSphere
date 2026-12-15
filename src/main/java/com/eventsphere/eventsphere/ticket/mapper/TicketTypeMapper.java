package com.eventsphere.eventsphere.ticket.mapper;

import com.eventsphere.eventsphere.ticket.dto.TicketTypeResponse;
import com.eventsphere.eventsphere.ticket.entity.TicketType;
import org.springframework.stereotype.Component;

@Component
public class TicketTypeMapper {

    public TicketTypeResponse toResponse(TicketType ticketType) {
        int sold = Math.max(0, ticketType.getTotalQuantity() - ticketType.getAvailableQuantity());
        return new TicketTypeResponse(
                ticketType.getId(),
                ticketType.getEvent().getId(),
                ticketType.getCategoryType(),
                ticketType.getName(),
                ticketType.getDescription(),
                ticketType.getPrice(),
                ticketType.getCurrency(),
                ticketType.getTotalQuantity(),
                ticketType.getAvailableQuantity(),
                sold,
                ticketType.getSaleStartAt(),
                ticketType.getSaleEndAt(),
                ticketType.getMaxPerOrder(),
                ticketType.isActive()
        );
    }
}
