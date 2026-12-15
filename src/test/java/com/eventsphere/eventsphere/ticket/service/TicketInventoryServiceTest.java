package com.eventsphere.eventsphere.ticket.service;

import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.ticket.entity.TicketCategoryType;
import com.eventsphere.eventsphere.ticket.entity.TicketType;
import com.eventsphere.eventsphere.ticket.repository.TicketTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketInventoryServiceTest {

    @Mock
    private TicketTypeRepository ticketTypeRepository;

    private TicketInventoryService inventoryService;
    private Event event;
    private TicketType tierA;
    private TicketType tierB;

    @BeforeEach
    void setUp() {
        inventoryService = new TicketInventoryService(ticketTypeRepository);
        event = new Event();
        event.setId(UUID.randomUUID());

        tierA = buildTier(UUID.fromString("00000000-0000-0000-0000-000000000001"), "Early Bird", 10, 4);
        tierB = buildTier(UUID.fromString("00000000-0000-0000-0000-000000000002"), "VIP", 5, 2);
    }

    @Test
    @SuppressWarnings("unchecked")
    void locksInDeterministicUuidOrderAndDecrementsAndRestoresInventory() {
        // Request in reverse order to verify deterministic ascending lock sorting
        Map<UUID, Integer> request = new LinkedHashMap<>();
        request.put(tierB.getId(), 2);
        request.put(tierA.getId(), 3);

        when(ticketTypeRepository.findAllByIdInForUpdate(any())).thenReturn(List.of(tierA, tierB));

        inventoryService.reserveTickets(event.getId(), request, Instant.now());

        ArgumentCaptor<Collection<UUID>> lockOrderCaptor = ArgumentCaptor.forClass(Collection.class);
        verify(ticketTypeRepository).findAllByIdInForUpdate(lockOrderCaptor.capture());
        assertThat(lockOrderCaptor.getValue()).containsExactly(tierA.getId(), tierB.getId());

        assertThat(tierA.getAvailableQuantity()).isEqualTo(7);
        assertThat(tierB.getAvailableQuantity()).isEqualTo(3);

        inventoryService.releaseTickets(Map.of(tierA.getId(), 3, tierB.getId(), 10));
        assertThat(tierA.getAvailableQuantity()).isEqualTo(10);
        assertThat(tierB.getAvailableQuantity()).isEqualTo(5); // capped at totalQuantity
    }

    @Test
    void rejectsOversellingAndMaxPerOrderAndOutsideSaleWindow() {
        when(ticketTypeRepository.findAllByIdInForUpdate(any())).thenReturn(List.of(tierB));

        // Exceeds maxPerOrder (2)
        assertThatThrownBy(() -> inventoryService.reserveTickets(
                event.getId(), Map.of(tierB.getId(), 3), Instant.now()
        )).isInstanceOf(BadRequestException.class);

        // Insufficient available inventory
        tierB.setMaxPerOrder(10);
        assertThatThrownBy(() -> inventoryService.reserveTickets(
                event.getId(), Map.of(tierB.getId(), 6), Instant.now()
        )).isInstanceOf(ConflictException.class);

        // Outside sale window
        Instant beforeSale = tierB.getSaleStartAt().minus(1, ChronoUnit.DAYS);
        assertThatThrownBy(() -> inventoryService.reserveTickets(
                event.getId(), Map.of(tierB.getId(), 1), beforeSale
        )).isInstanceOf(ConflictException.class);
    }

    private TicketType buildTier(UUID id, String name, int quantity, int maxPerOrder) {
        TicketType tier = new TicketType();
        tier.setId(id);
        tier.setEvent(event);
        tier.setCategoryType(TicketCategoryType.REGULAR);
        tier.setName(name);
        tier.setPrice(new BigDecimal("100.0000"));
        tier.setCurrency("ETB");
        tier.setTotalQuantity(quantity);
        tier.setAvailableQuantity(quantity);
        tier.setMaxPerOrder(maxPerOrder);
        tier.setSaleStartAt(Instant.now().minus(1, ChronoUnit.DAYS));
        tier.setSaleEndAt(Instant.now().plus(5, ChronoUnit.DAYS));
        tier.setActive(true);
        return tier;
    }
}
