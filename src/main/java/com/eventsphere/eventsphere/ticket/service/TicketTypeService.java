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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Organizer ticket tier management and public ticket tier discovery.
 */
@Service
public class TicketTypeService {

    private final TicketTypeRepository ticketTypeRepository;
    private final BookingItemRepository bookingItemRepository;
    private final EventService eventService;
    private final TicketTypeMapper ticketTypeMapper;

    public TicketTypeService(
            TicketTypeRepository ticketTypeRepository,
            BookingItemRepository bookingItemRepository,
            EventService eventService,
            TicketTypeMapper ticketTypeMapper
    ) {
        this.ticketTypeRepository = ticketTypeRepository;
        this.bookingItemRepository = bookingItemRepository;
        this.eventService = eventService;
        this.ticketTypeMapper = ticketTypeMapper;
    }

    @Transactional(readOnly = true)
    public List<TicketTypeResponse> listPublicTicketTypes(UUID eventId) {
        Event event = eventService.loadEvent(eventId);
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new ResourceNotFoundException("Event not found");
        }
        return ticketTypeRepository.findByEventIdAndActiveTrueOrderByPriceAsc(eventId).stream()
                .map(ticketTypeMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TicketTypeResponse> listOrganizerTicketTypes(UUID organizerId, UUID eventId) {
        eventService.loadOwnedEvent(organizerId, eventId);
        return ticketTypeRepository.findByEventIdOrderByPriceAsc(eventId).stream()
                .map(ticketTypeMapper::toResponse)
                .toList();
    }

    @Transactional
    public TicketTypeResponse createTicketType(UUID organizerId, UUID eventId, CreateTicketTypeRequest request) {
        Event event = eventService.loadOwnedEvent(organizerId, eventId);
        ensureEventModifiable(event);

        String normalizedName = request.name().trim();
        if (ticketTypeRepository.existsByEventIdAndNameIgnoreCase(eventId, normalizedName)) {
            throw new ConflictException("A ticket type with this name already exists for the event");
        }

        BigDecimal normalizedPrice = validateAndNormalizePrice(request.categoryType(), request.price());
        validateSaleWindowAndLimits(request.saleStartAt(), request.saleEndAt(), request.totalQuantity(), request.maxPerOrder(), event);

        int allocatedCapacity = ticketTypeRepository.sumTotalQuantityByEventId(eventId);
        if (allocatedCapacity + request.totalQuantity() > event.getTotalCapacity()) {
            throw new BadRequestException(
                    "Total ticket quantities (" + (allocatedCapacity + request.totalQuantity())
                            + ") exceed event capacity (" + event.getTotalCapacity() + ")"
            );
        }

        TicketType ticketType = new TicketType();
        ticketType.setEvent(event);
        ticketType.setCategoryType(request.categoryType());
        ticketType.setName(normalizedName);
        ticketType.setDescription(trimToNull(request.description()));
        ticketType.setPrice(normalizedPrice);
        ticketType.setCurrency(event.getCurrency());
        ticketType.setTotalQuantity(request.totalQuantity());
        ticketType.setAvailableQuantity(request.totalQuantity());
        ticketType.setSaleStartAt(request.saleStartAt());
        ticketType.setSaleEndAt(request.saleEndAt());
        ticketType.setMaxPerOrder(request.maxPerOrder());
        ticketType.setActive(true);

        return ticketTypeMapper.toResponse(ticketTypeRepository.save(ticketType));
    }

    @Transactional
    public TicketTypeResponse updateTicketType(
            UUID organizerId,
            UUID eventId,
            UUID ticketTypeId,
            UpdateTicketTypeRequest request
    ) {
        Event event = eventService.loadOwnedEvent(organizerId, eventId);
        ensureEventModifiable(event);

        TicketType existing = ticketTypeRepository.findByIdAndEventIdForUpdate(ticketTypeId, eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket type not found"));

        String normalizedName = request.name().trim();
        if (!existing.getName().equalsIgnoreCase(normalizedName)
                && ticketTypeRepository.existsByEventIdAndNameIgnoreCase(eventId, normalizedName)) {
            throw new ConflictException("A ticket type with this name already exists for the event");
        }

        BigDecimal normalizedPrice = validateAndNormalizePrice(request.categoryType(), request.price());
        validateSaleWindowAndLimits(request.saleStartAt(), request.saleEndAt(), request.totalQuantity(), request.maxPerOrder(), event);

        int soldQuantity = existing.getTotalQuantity() - existing.getAvailableQuantity();
        if (request.totalQuantity() < soldQuantity) {
            throw new ConflictException(
                    "Total quantity cannot be reduced below already reserved/sold quantity (" + soldQuantity + ")"
            );
        }

        int allocatedOther = ticketTypeRepository.sumTotalQuantityByEventId(eventId) - existing.getTotalQuantity();
        if (allocatedOther + request.totalQuantity() > event.getTotalCapacity()) {
            throw new BadRequestException("Updated ticket quantities exceed event capacity (" + event.getTotalCapacity() + ")");
        }

        existing.setCategoryType(request.categoryType());
        existing.setName(normalizedName);
        existing.setDescription(trimToNull(request.description()));
        existing.setPrice(normalizedPrice);
        existing.setTotalQuantity(request.totalQuantity());
        existing.setAvailableQuantity(request.totalQuantity() - soldQuantity);
        existing.setSaleStartAt(request.saleStartAt());
        existing.setSaleEndAt(request.saleEndAt());
        existing.setMaxPerOrder(request.maxPerOrder());
        existing.setActive(request.active());

        return ticketTypeMapper.toResponse(ticketTypeRepository.save(existing));
    }

    @Transactional
    public TicketTypeResponse updateTicketTypeStatus(
            UUID organizerId,
            UUID eventId,
            UUID ticketTypeId,
            boolean active
    ) {
        eventService.loadOwnedEvent(organizerId, eventId);
        TicketType existing = ticketTypeRepository.findByIdAndEventId(ticketTypeId, eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket type not found"));
        existing.setActive(active);
        return ticketTypeMapper.toResponse(ticketTypeRepository.save(existing));
    }

    @Transactional
    public void deleteTicketType(UUID organizerId, UUID eventId, UUID ticketTypeId) {
        Event event = eventService.loadOwnedEvent(organizerId, eventId);
        ensureEventModifiable(event);

        TicketType existing = ticketTypeRepository.findByIdAndEventIdForUpdate(ticketTypeId, eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket type not found"));

        int soldQuantity = existing.getTotalQuantity() - existing.getAvailableQuantity();
        if (soldQuantity > 0 || bookingItemRepository.existsByTicketTypeId(ticketTypeId)) {
            throw new ConflictException("Ticket types with existing bookings cannot be deleted; deactivate instead");
        }
        ticketTypeRepository.delete(existing);
    }

    private void ensureEventModifiable(Event event) {
        if (event.getStatus() == EventStatus.CANCELLED || event.getStatus() == EventStatus.COMPLETED) {
            throw new ConflictException("Cannot modify ticket types for cancelled or completed events");
        }
    }

    private BigDecimal validateAndNormalizePrice(TicketCategoryType categoryType, BigDecimal rawPrice) {
        BigDecimal price = rawPrice.setScale(4, RoundingMode.HALF_UP);
        if (categoryType == TicketCategoryType.FREE && price.compareTo(BigDecimal.ZERO) != 0) {
            throw new BadRequestException("FREE ticket types must have a price of 0");
        }
        if (categoryType != TicketCategoryType.FREE && price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Paid ticket types must have a price greater than 0");
        }
        return price;
    }

    private void validateSaleWindowAndLimits(
            Instant saleStartAt,
            Instant saleEndAt,
            int totalQuantity,
            int maxPerOrder,
            Event event
    ) {
        if (!saleEndAt.isAfter(saleStartAt)) {
            throw new BadRequestException("Ticket sale end time must be after sale start time");
        }
        if (saleEndAt.isAfter(event.getEndAt())) {
            throw new BadRequestException("Ticket sale end time cannot be after event end time");
        }
        if (maxPerOrder > totalQuantity) {
            throw new BadRequestException("Maximum per-order quantity cannot exceed total ticket quantity");
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
