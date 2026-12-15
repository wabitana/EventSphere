package com.eventsphere.eventsphere.ticket.service;

import com.eventsphere.eventsphere.booking.repository.BookingItemRepository;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.ticket.dto.CreateTicketTypeRequest;
import com.eventsphere.eventsphere.ticket.dto.TicketTypeResponse;
import com.eventsphere.eventsphere.ticket.dto.UpdateTicketTypeRequest;
import com.eventsphere.eventsphere.ticket.entity.TicketCategoryType;
import com.eventsphere.eventsphere.ticket.entity.TicketType;
import com.eventsphere.eventsphere.ticket.mapper.TicketTypeMapper;
import com.eventsphere.eventsphere.ticket.repository.TicketTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketTypeServiceTest {

    @Mock
    private TicketTypeRepository ticketTypeRepository;
    @Mock
    private BookingItemRepository bookingItemRepository;
    @Mock
    private EventService eventService;

    private TicketTypeService ticketTypeService;
    private UUID organizerId;
    private Event event;

    @BeforeEach
    void setUp() {
        ticketTypeService = new TicketTypeService(
                ticketTypeRepository,
                bookingItemRepository,
                eventService,
                new TicketTypeMapper()
        );
        organizerId = UUID.randomUUID();
        event = new Event();
        event.setId(UUID.randomUUID());
        event.setCurrency("ETB");
        event.setTotalCapacity(200);
        event.setStatus(EventStatus.DRAFT);
        event.setEndAt(Instant.now().plus(20, ChronoUnit.DAYS));
    }

    @Test
    void validatesFreeAndPaidPricingRulesAndCapacityBudget() {
        when(eventService.loadOwnedEvent(organizerId, event.getId())).thenReturn(event);
        when(ticketTypeRepository.existsByEventIdAndNameIgnoreCase(any(), any())).thenReturn(false);

        Instant saleStart = Instant.now().plus(1, ChronoUnit.DAYS);
        Instant saleEnd = saleStart.plus(10, ChronoUnit.DAYS);

        CreateTicketTypeRequest invalidFree = new CreateTicketTypeRequest(
                TicketCategoryType.FREE, "Free Pass", null, new BigDecimal("10.00"), 50, saleStart, saleEnd, 2
        );
        assertThatThrownBy(() -> ticketTypeService.createTicketType(organizerId, event.getId(), invalidFree))
                .isInstanceOf(BadRequestException.class);

        when(ticketTypeRepository.sumTotalQuantityByEventId(event.getId())).thenReturn(150);
        CreateTicketTypeRequest overCapacity = new CreateTicketTypeRequest(
                TicketCategoryType.VIP, "VIP", null, new BigDecimal("500.00"), 60, saleStart, saleEnd, 5
        );
        assertThatThrownBy(() -> ticketTypeService.createTicketType(organizerId, event.getId(), overCapacity))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void updateProtectsSoldQuantityAndAdjustsAvailableInventory() {
        UUID tierId = UUID.randomUUID();
        Instant saleStart = Instant.now().plus(1, ChronoUnit.DAYS);
        Instant saleEnd = saleStart.plus(10, ChronoUnit.DAYS);

        TicketType existing = new TicketType();
        existing.setId(tierId);
        existing.setEvent(event);
        existing.setCategoryType(TicketCategoryType.REGULAR);
        existing.setName("General");
        existing.setPrice(new BigDecimal("250.0000"));
        existing.setCurrency("ETB");
        existing.setTotalQuantity(100);
        existing.setAvailableQuantity(60); // 40 sold/reserved

        when(eventService.loadOwnedEvent(organizerId, event.getId())).thenReturn(event);
        when(ticketTypeRepository.findByIdAndEventIdForUpdate(tierId, event.getId())).thenReturn(Optional.of(existing));
        when(ticketTypeRepository.sumTotalQuantityByEventId(event.getId())).thenReturn(100);
        when(ticketTypeRepository.save(any(TicketType.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateTicketTypeRequest shrinkBelowSold = new UpdateTicketTypeRequest(
                TicketCategoryType.REGULAR, "General", null, new BigDecimal("250.00"), 30, saleStart, saleEnd, 5, true
        );
        assertThatThrownBy(() -> ticketTypeService.updateTicketType(organizerId, event.getId(), tierId, shrinkBelowSold))
                .isInstanceOf(ConflictException.class);

        UpdateTicketTypeRequest validExpand = new UpdateTicketTypeRequest(
                TicketCategoryType.REGULAR, "General", null, new BigDecimal("250.00"), 120, saleStart, saleEnd, 5, true
        );
        TicketTypeResponse updated = ticketTypeService.updateTicketType(organizerId, event.getId(), tierId, validExpand);
        assertThat(updated.totalQuantity()).isEqualTo(120);
        assertThat(updated.availableQuantity()).isEqualTo(80);
        assertThat(updated.soldQuantity()).isEqualTo(40);
    }

    @Test
    void deleteRejectsSoldTicketTypeAndPublicHidesUnpublishedEvent() {
        UUID tierId = UUID.randomUUID();
        TicketType soldTier = new TicketType();
        soldTier.setId(tierId);
        soldTier.setEvent(event);
        soldTier.setTotalQuantity(50);
        soldTier.setAvailableQuantity(49);

        when(eventService.loadOwnedEvent(organizerId, event.getId())).thenReturn(event);
        when(ticketTypeRepository.findByIdAndEventIdForUpdate(tierId, event.getId())).thenReturn(Optional.of(soldTier));

        assertThatThrownBy(() -> ticketTypeService.deleteTicketType(organizerId, event.getId(), tierId))
                .isInstanceOf(ConflictException.class);

        when(eventService.loadEvent(event.getId())).thenReturn(event);
        assertThatThrownBy(() -> ticketTypeService.listPublicTicketTypes(event.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
