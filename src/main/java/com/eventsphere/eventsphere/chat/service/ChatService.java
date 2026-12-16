package com.eventsphere.eventsphere.chat.service;

import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.chat.dto.ChatContactResponse;
import com.eventsphere.eventsphere.chat.dto.ChatConversationResponse;
import com.eventsphere.eventsphere.chat.dto.ChatMessageResponse;
import com.eventsphere.eventsphere.chat.dto.ChatUnreadCountResponse;
import com.eventsphere.eventsphere.chat.dto.SendChatMessageRequest;
import com.eventsphere.eventsphere.chat.dto.StartChatRequest;
import com.eventsphere.eventsphere.chat.entity.ChatConversation;
import com.eventsphere.eventsphere.chat.entity.ChatMessage;
import com.eventsphere.eventsphere.chat.repository.ChatConversationRepository;
import com.eventsphere.eventsphere.chat.repository.ChatMessageRepository;
import com.eventsphere.eventsphere.checkin.entity.EventStaffAssignment;
import com.eventsphere.eventsphere.checkin.repository.EventStaffAssignmentRepository;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.repository.EventRepository;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.user.entity.OrganizerProfile;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.entity.UserStatus;
import com.eventsphere.eventsphere.user.repository.OrganizerProfileRepository;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ChatService {

    private final ChatConversationRepository conversationRepository;
    private final ChatMessageRepository messageRepository;
    private final UserRepository userRepository;
    private final OrganizerProfileRepository organizerProfileRepository;
    private final EventService eventService;
    private final EventRepository eventRepository;
    private final BookingRepository bookingRepository;
    private final EventStaffAssignmentRepository staffAssignmentRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatService(
            ChatConversationRepository conversationRepository,
            ChatMessageRepository messageRepository,
            UserRepository userRepository,
            OrganizerProfileRepository organizerProfileRepository,
            EventService eventService,
            EventRepository eventRepository,
            BookingRepository bookingRepository,
            EventStaffAssignmentRepository staffAssignmentRepository,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.organizerProfileRepository = organizerProfileRepository;
        this.eventService = eventService;
        this.eventRepository = eventRepository;
        this.bookingRepository = bookingRepository;
        this.staffAssignmentRepository = staffAssignmentRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @Transactional
    public ChatConversationResponse startOrGetConversation(UUID currentUserId, StartChatRequest request) {
        User currentUser = loadUser(currentUserId);
        Event event = request.eventId() != null ? eventService.loadEvent(request.eventId()) : null;

        User organizer;
        User participant;

        if (request.organizerId() != null || (event != null && request.targetUserId() == null)) {
            UUID orgId = request.organizerId() != null ? request.organizerId() : event.getOrganizer().getId();
            if (orgId.equals(currentUserId)) {
                throw new BadRequestException("You cannot start a chat with yourself");
            }
            organizer = loadUser(orgId);
            if (organizer.getRole() != UserRole.ORGANIZER) {
                throw new BadRequestException("Selected recipient is not an event organizer");
            }
            participant = currentUser;
        } else if (request.targetUserId() != null) {
            if (request.targetUserId().equals(currentUserId)) {
                throw new BadRequestException("You cannot start a chat with yourself");
            }
            User target = loadUser(request.targetUserId());
            if (currentUser.getRole() == UserRole.ORGANIZER && target.getRole() != UserRole.ORGANIZER) {
                organizer = currentUser;
                participant = target;
            } else if (target.getRole() == UserRole.ORGANIZER) {
                organizer = target;
                participant = currentUser;
            } else {
                throw new BadRequestException("Direct chats connect Event Organizers with attendees, staff, or administrators");
            }
        } else {
            throw new BadRequestException("Specify an organizer or recipient user to start a conversation");
        }

        ChatConversation conversation = conversationRepository
                .findByOrganizerIdAndParticipantId(organizer.getId(), participant.getId())
                .orElse(null);

        if (conversation == null) {
            conversation = new ChatConversation();
            conversation.setOrganizer(organizer);
            conversation.setParticipant(participant);
            conversation.setEvent(event);
            conversation.setSubject(resolveSubject(request.subject(), event));
            conversation.setLastMessageAt(Instant.now());
            conversation = conversationRepository.saveAndFlush(conversation);
        } else if (event != null && conversation.getEvent() == null) {
            conversation.setEvent(event);
            if (conversation.getSubject() == null) {
                conversation.setSubject(resolveSubject(request.subject(), event));
            }
            conversation = conversationRepository.saveAndFlush(conversation);
        }

        if (request.initialMessage() != null && !request.initialMessage().isBlank()) {
            persistAndDispatchMessage(conversation, currentUser, request.initialMessage());
        }

        long unread = messageRepository
                .countUnreadByConversationIds(List.of(conversation.getId()), currentUserId)
                .stream()
                .mapToLong(row -> ((Number) row[1]).longValue())
                .sum();

        return toConversationResponse(conversation, currentUserId, unread);
    }

    @Transactional(readOnly = true)
    public PagedResponse<ChatConversationResponse> listMyConversations(UUID userId, Pageable pageable) {
        Page<ChatConversation> page = conversationRepository.findAllForUser(userId, pageable);
        List<UUID> ids = page.getContent().stream().map(ChatConversation::getId).toList();
        Map<UUID, Long> unreadMap = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Object[] row : messageRepository.countUnreadByConversationIds(ids, userId)) {
                unreadMap.put((UUID) row[0], ((Number) row[1]).longValue());
            }
        }
        return PagedResponse.from(page.map(c ->
                toConversationResponse(c, userId, unreadMap.getOrDefault(c.getId(), 0L))
        ));
    }

    @Transactional
    public PagedResponse<ChatMessageResponse> getMessages(UUID userId, UUID conversationId, Pageable pageable) {
        ChatConversation conversation = loadMemberConversation(userId, conversationId);
        int marked = messageRepository.markConversationRead(conversationId, userId, Instant.now());
        if (marked > 0) {
            publishSignal(conversation, "MESSAGES_READ", userId, null);
        }
        Page<ChatMessage> page = messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId, pageable);
        return PagedResponse.from(page.map(m -> toMessageResponse(m, userId)));
    }

    @Transactional
    public ChatMessageResponse sendMessage(UUID userId, UUID conversationId, SendChatMessageRequest request) {
        ChatConversation conversation = loadMemberConversation(userId, conversationId);
        User sender = loadUser(userId);
        ChatMessage saved = persistAndDispatchMessage(conversation, sender, request.content());
        return toMessageResponse(saved, userId);
    }

    @Transactional
    public void markRead(UUID userId, UUID conversationId) {
        ChatConversation conversation = loadMemberConversation(userId, conversationId);
        int marked = messageRepository.markConversationRead(conversationId, userId, Instant.now());
        if (marked > 0) {
            publishSignal(conversation, "MESSAGES_READ", userId, null);
        }
    }

    @Transactional(readOnly = true)
    public ChatUnreadCountResponse getUnreadCount(UUID userId) {
        return new ChatUnreadCountResponse(
                messageRepository.countTotalUnreadForUser(userId),
                messageRepository.countUnreadConversationsForUser(userId)
        );
    }

    @Transactional(readOnly = true)
    public List<ChatContactResponse> listAvailableContacts(UUID currentUserId) {
        User current = loadUser(currentUserId);
        Map<UUID, ChatContactResponse> contacts = new LinkedHashMap<>();

        if (current.getRole() == UserRole.ORGANIZER) {
            List<Event> myEvents = eventRepository.findByOrganizerId(currentUserId);
            for (Event ev : myEvents) {
                for (EventStaffAssignment sa : staffAssignmentRepository.findByEventIdAndActiveTrue(ev.getId())) {
                    User staff = sa.getStaffUser();
                    if (!staff.getId().equals(currentUserId) && staff.getStatus() == UserStatus.ACTIVE) {
                        contacts.putIfAbsent(staff.getId(), new ChatContactResponse(
                                staff.getId(), staff.getFullName(), staff.getRole().name(),
                                null, "Event Staff · " + ev.getTitle(), ev.getId()
                        ));
                    }
                }
                for (Booking b : bookingRepository.findByEventIdOrderByCreatedAtDesc(ev.getId(), PageRequest.of(0, 50))) {
                    User attendee = b.getAttendee();
                    if (!attendee.getId().equals(currentUserId) && attendee.getStatus() == UserStatus.ACTIVE) {
                        contacts.putIfAbsent(attendee.getId(), new ChatContactResponse(
                                attendee.getId(), attendee.getFullName(), attendee.getRole().name(),
                                null, "Attendee · " + ev.getTitle(), ev.getId()
                        ));
                    }
                }
            }
            for (User admin : userRepository.findByRole(UserRole.SUPER_ADMIN, PageRequest.of(0, 20))) {
                if (!admin.getId().equals(currentUserId) && admin.getStatus() == UserStatus.ACTIVE) {
                    contacts.putIfAbsent(admin.getId(), new ChatContactResponse(
                            admin.getId(), admin.getFullName(), admin.getRole().name(),
                            "EventSphere Admin", "Platform Support & Moderation", null
                    ));
                }
            }
        } else {
            for (Booking b : bookingRepository.findByAttendeeIdOrderByCreatedAtDesc(currentUserId, PageRequest.of(0, 30))) {
                User org = b.getEvent().getOrganizer();
                if (!org.getId().equals(currentUserId) && org.getStatus() == UserStatus.ACTIVE) {
                    contacts.putIfAbsent(org.getId(), new ChatContactResponse(
                            org.getId(), org.getFullName(), org.getRole().name(),
                            null, "Booked Event · " + b.getEvent().getTitle(), b.getEvent().getId()
                    ));
                }
            }
            for (EventStaffAssignment sa : staffAssignmentRepository.findByStaffUserIdAndActiveTrue(currentUserId)) {
                User org = sa.getEvent().getOrganizer();
                if (!org.getId().equals(currentUserId) && org.getStatus() == UserStatus.ACTIVE) {
                    contacts.putIfAbsent(org.getId(), new ChatContactResponse(
                            org.getId(), org.getFullName(), org.getRole().name(),
                            null, "Assigned Staff · " + sa.getEvent().getTitle(), sa.getEvent().getId()
                    ));
                }
            }
            List<User> allOrganizers = userRepository
                    .findByRole(UserRole.ORGANIZER, PageRequest.of(0, 100))
                    .getContent();
            Map<UUID, String> orgNames = new HashMap<>();
            if (!allOrganizers.isEmpty()) {
                for (OrganizerProfile p : organizerProfileRepository.findByUserIdIn(
                        allOrganizers.stream().map(User::getId).toList())) {
                    orgNames.put(p.getUser().getId(), p.getOrganizationName());
                }
            }
            for (User org : allOrganizers) {
                if (!org.getId().equals(currentUserId) && org.getStatus() == UserStatus.ACTIVE) {
                    String orgName = orgNames.get(org.getId());
                    contacts.compute(org.getId(), (k, existing) -> {
                        if (existing != null) {
                            return new ChatContactResponse(
                                    existing.userId(), existing.fullName(), existing.role(),
                                    orgName, existing.contextLabel(), existing.suggestedEventId()
                            );
                        }
                        return new ChatContactResponse(
                                org.getId(), org.getFullName(), org.getRole().name(),
                                orgName, orgName != null ? orgName : "Event Organizer", null
                        );
                    });
                }
            }
        }

        return new ArrayList<>(contacts.values());
    }

    private ChatMessage persistAndDispatchMessage(ChatConversation conversation, User sender, String rawContent) {
        String trimmed = rawContent.trim();
        if (trimmed.isEmpty()) {
            throw new BadRequestException("Message cannot be empty");
        }
        ChatMessage msg = new ChatMessage();
        msg.setConversation(conversation);
        msg.setSender(sender);
        msg.setContent(trimmed);
        msg.setRead(false);
        ChatMessage saved = messageRepository.saveAndFlush(msg);

        String preview = trimmed.length() > 160 ? trimmed.substring(0, 157) + "..." : trimmed;
        conversation.setLastMessagePreview(preview);
        conversation.setLastMessageAt(saved.getCreatedAt() != null ? saved.getCreatedAt() : Instant.now());
        conversationRepository.save(conversation);

        publishSignal(conversation, "NEW_MESSAGE", sender.getId(), saved.getId());
        return saved;
    }

    private void publishSignal(ChatConversation conversation, String eventType, UUID actorId, UUID messageId) {
        UUID recipientId = conversation.getOrganizer().getId().equals(actorId)
                ? conversation.getParticipant().getId()
                : conversation.getOrganizer().getId();

        ChatSignal payload = new ChatSignal(
                eventType,
                conversation.getId().toString(),
                actorId.toString(),
                messageId != null ? messageId.toString() : null,
                Instant.now()
        );

        messagingTemplate.convertAndSend("/topic/chat/conversations/" + conversation.getId(), payload);
        messagingTemplate.convertAndSend("/topic/chat/user/" + recipientId, payload);
    }

    public record ChatSignal(
            String type,
            String conversationId,
            String actorId,
            String messageId,
            Instant timestamp
    ) {
    }

    private ChatConversation loadMemberConversation(UUID userId, UUID conversationId) {
        ChatConversation c = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found"));
        if (!c.getOrganizer().getId().equals(userId) && !c.getParticipant().getId().equals(userId)) {
            throw new ForbiddenException("You do not have access to this conversation");
        }
        return c;
    }

    private User loadUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private String resolveSubject(String customSubject, Event event) {
        if (customSubject != null && !customSubject.isBlank()) {
            return customSubject.trim();
        }
        return event != null ? event.getTitle() : null;
    }

    private ChatConversationResponse toConversationResponse(ChatConversation c, UUID viewerId, long unreadCount) {
        boolean viewerIsOrganizer = c.getOrganizer().getId().equals(viewerId);
        User other = viewerIsOrganizer ? c.getParticipant() : c.getOrganizer();
        return new ChatConversationResponse(
                c.getId(),
                c.getOrganizer().getId(),
                c.getOrganizer().getFullName(),
                c.getParticipant().getId(),
                c.getParticipant().getFullName(),
                c.getParticipant().getRole().name(),
                other.getId(),
                other.getFullName(),
                other.getRole().name(),
                c.getEvent() != null ? c.getEvent().getId() : null,
                c.getEvent() != null ? c.getEvent().getTitle() : null,
                c.getSubject(),
                c.getLastMessagePreview(),
                c.getLastMessageAt(),
                unreadCount
        );
    }

    private ChatMessageResponse toMessageResponse(ChatMessage m, UUID viewerId) {
        User sender = m.getSender();
        return new ChatMessageResponse(
                m.getId(),
                m.getConversation().getId(),
                sender.getId(),
                sender.getFullName(),
                sender.getRole().name(),
                sender.getId().equals(viewerId),
                m.getContent(),
                m.isRead(),
                m.getReadAt(),
                m.getCreatedAt()
        );
    }
}
