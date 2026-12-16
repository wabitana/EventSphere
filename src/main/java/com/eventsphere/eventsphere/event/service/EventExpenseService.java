package com.eventsphere.eventsphere.event.service;

import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.event.dto.EventBudgetSummaryResponse;
import com.eventsphere.eventsphere.event.dto.EventExpenseRequest;
import com.eventsphere.eventsphere.event.dto.EventExpenseResponse;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.entity.EventExpense;
import com.eventsphere.eventsphere.event.repository.EventExpenseRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class EventExpenseService {

    private final EventExpenseRepository expenseRepository;
    private final EventService eventService;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;

    public EventExpenseService(
            EventExpenseRepository expenseRepository,
            EventService eventService,
            BookingRepository bookingRepository,
            UserRepository userRepository
    ) {
        this.expenseRepository = expenseRepository;
        this.eventService = eventService;
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public EventBudgetSummaryResponse getBudgetSummary(UUID organizerId, UUID eventId) {
        Event event = eventService.loadOwnedEvent(organizerId, eventId);
        List<EventExpenseResponse> expenses = expenseRepository.findByEventIdOrderByIncurredAtDesc(eventId).stream()
                .map(this::toResponse)
                .toList();

        BigDecimal totalExpenses = expenses.stream()
                .map(EventExpenseResponse::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(4, RoundingMode.HALF_UP);

        BigDecimal netRevenue = bookingRepository.findByEventIdOrderByCreatedAtDesc(eventId, PageRequest.of(0, 2000))
                .stream()
                .filter(b -> b.getStatus() == BookingStatus.CONFIRMED)
                .map(b -> b.getNetAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(4, RoundingMode.HALF_UP);

        BigDecimal netProfit = netRevenue.subtract(totalExpenses).setScale(4, RoundingMode.HALF_UP);
        return new EventBudgetSummaryResponse(netRevenue, totalExpenses, netProfit, event.getCurrency(), expenses);
    }

    @Transactional
    public EventExpenseResponse addExpense(UUID organizerId, UUID eventId, EventExpenseRequest req) {
        Event event = eventService.loadOwnedEvent(organizerId, eventId);
        User organizer = userRepository.findById(organizerId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        EventExpense expense = new EventExpense();
        expense.setEvent(event);
        expense.setOrganizer(organizer);
        expense.setTitle(req.title().trim());
        expense.setCategory(req.category().trim());
        expense.setAmount(req.amount().setScale(4, RoundingMode.HALF_UP));
        expense.setCurrency(event.getCurrency());
        expense.setNotes(req.notes() != null && !req.notes().isBlank() ? req.notes().trim() : null);
        expense.setIncurredAt(req.incurredAt() != null ? req.incurredAt() : Instant.now());
        return toResponse(expenseRepository.save(expense));
    }

    @Transactional
    public void deleteExpense(UUID organizerId, UUID eventId, UUID expenseId) {
        eventService.loadOwnedEvent(organizerId, eventId);
        EventExpense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found"));
        if (!expense.getEvent().getId().equals(eventId)) {
            throw new BadRequestException("Expense does not belong to this event");
        }
        expenseRepository.delete(expense);
    }

    private EventExpenseResponse toResponse(EventExpense e) {
        return new EventExpenseResponse(
                e.getId(),
                e.getEvent().getId(),
                e.getTitle(),
                e.getCategory(),
                e.getAmount(),
                e.getCurrency(),
                e.getNotes(),
                e.getIncurredAt()
        );
    }
}
