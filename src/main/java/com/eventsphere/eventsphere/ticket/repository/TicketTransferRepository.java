package com.eventsphere.eventsphere.ticket.repository;

import com.eventsphere.eventsphere.ticket.entity.TicketTransfer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TicketTransferRepository extends JpaRepository<TicketTransfer, UUID> {

    List<TicketTransfer> findByIssuedTicketIdOrderByTransferredAtDesc(UUID issuedTicketId);
}
