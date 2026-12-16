package com.eventsphere.eventsphere.event.repository;

import com.eventsphere.eventsphere.event.entity.EventExpense;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EventExpenseRepository extends JpaRepository<EventExpense, UUID> {

    List<EventExpense> findByEventIdOrderByIncurredAtDesc(UUID eventId);
}
