package com.eventsphere.eventsphere.ticket.service;

import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.ticket.entity.TicketType;
import com.eventsphere.eventsphere.ticket.repository.TicketTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Concurrency-safe ticket inventory reservation and release engine using deterministic
 * pessimistic row locks ({@code SELECT ... FOR UPDATE}) to prevent overselling and deadlocks.
 */
@Service
public class TicketInventoryService {

    private final TicketTypeRepository ticketTypeRepository;

    public TicketInventoryService(TicketTypeRepository ticketTypeRepository) {
        this.ticketTypeRepository = ticketTypeRepository;
    }

    @Transactional
    public Map<UUID, TicketType> reserveTickets(
            UUID eventId,
            Map<UUID, Integer> requestedQuantities,
            Instant now
    ) {
        if (requestedQuantities == null || requestedQuantities.isEmpty()) {
            throw new BadRequestException("At least one ticket item is required");
        }

        List<UUID> sortedIds = requestedQuantities.keySet().stream()
                .sorted(Comparator.naturalOrder())
                .toList();

        List<TicketType> lockedTiers = ticketTypeRepository.findAllByIdInForUpdate(sortedIds);
        if (lockedTiers.size() != sortedIds.size()) {
            throw new ResourceNotFoundException("One or more requested ticket types do not exist");
        }

        Map<UUID, TicketType> tierById = new LinkedHashMap<>();
        for (TicketType tier : lockedTiers) {
            tierById.put(tier.getId(), tier);
        }

        for (UUID ticketTypeId : sortedIds) {
            int quantity = requestedQuantities.getOrDefault(ticketTypeId, 0);
            if (quantity <= 0) {
                throw new BadRequestException("Ticket quantity must be at least 1");
            }

            TicketType tier = tierById.get(ticketTypeId);
            if (!tier.getEvent().getId().equals(eventId)) {
                throw new BadRequestException("Ticket type does not belong to the specified event");
            }
            if (!tier.isActive()) {
                throw new ConflictException("Ticket tier '" + tier.getName() + "' is not currently active");
            }
            if (now.isBefore(tier.getSaleStartAt()) || now.isAfter(tier.getSaleEndAt())) {
                throw new ConflictException("Ticket tier '" + tier.getName() + "' is outside its sale window");
            }
            if (quantity > tier.getMaxPerOrder()) {
                throw new BadRequestException(
                        "Requested quantity (" + quantity + ") exceeds max per order ("
                                + tier.getMaxPerOrder() + ") for '" + tier.getName() + "'"
                );
            }
            if (tier.getAvailableQuantity() < quantity) {
                throw new ConflictException(
                        "Insufficient inventory for '" + tier.getName() + "': available=" + tier.getAvailableQuantity()
                );
            }

            tier.setAvailableQuantity(tier.getAvailableQuantity() - quantity);
        }

        ticketTypeRepository.saveAll(new ArrayList<>(tierById.values()));
        return tierById;
    }

    @Transactional
    public void releaseTickets(Map<UUID, Integer> quantitiesToRestore) {
        if (quantitiesToRestore == null || quantitiesToRestore.isEmpty()) {
            return;
        }

        List<UUID> sortedIds = quantitiesToRestore.keySet().stream()
                .sorted(Comparator.naturalOrder())
                .toList();

        List<TicketType> lockedTiers = ticketTypeRepository.findAllByIdInForUpdate(sortedIds);
        for (TicketType tier : lockedTiers) {
            int restoreQty = quantitiesToRestore.getOrDefault(tier.getId(), 0);
            if (restoreQty > 0) {
                int updated = Math.min(tier.getTotalQuantity(), tier.getAvailableQuantity() + restoreQty);
                tier.setAvailableQuantity(updated);
            }
        }
        ticketTypeRepository.saveAll(lockedTiers);
    }
}
