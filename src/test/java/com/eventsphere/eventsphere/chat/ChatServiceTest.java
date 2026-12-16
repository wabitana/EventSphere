package com.eventsphere.eventsphere.chat;

import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.chat.dto.ChatConversationResponse;
import com.eventsphere.eventsphere.chat.dto.ChatMessageResponse;
import com.eventsphere.eventsphere.chat.dto.SendChatMessageRequest;
import com.eventsphere.eventsphere.chat.dto.StartChatRequest;
import com.eventsphere.eventsphere.chat.entity.ChatConversation;
import com.eventsphere.eventsphere.chat.entity.ChatMessage;
import com.eventsphere.eventsphere.chat.repository.ChatConversationRepository;
import com.eventsphere.eventsphere.chat.repository.ChatMessageRepository;
import com.eventsphere.eventsphere.chat.service.ChatService;
import com.eventsphere.eventsphere.checkin.repository.EventStaffAssignmentRepository;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.repository.EventRepository;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.repository.OrganizerProfileRepository;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock private ChatConversationRepository conversationRepository;
    @Mock private ChatMessageRepository messageRepository;
    @Mock private UserRepository userRepository;
    @Mock private OrganizerProfileRepository organizerProfileRepository;
    @Mock private EventService eventService;
    @Mock private EventRepository eventRepository;
    @Mock private BookingRepository bookingRepository;
    @Mock private EventStaffAssignmentRepository staffAssignmentRepository;
    @Mock private SimpMessagingTemplate messagingTemplate;

    private ChatService chatService;
    private UUID organizerId;
    private UUID attendeeId;
    private UUID strangerId;
    private UUID eventId;
    private User organizer;
    private User attendee;
    private Event event;

    @BeforeEach
    void setUp() {
        chatService = new ChatService(
                conversationRepository,
                messageRepository,
                userRepository,
                organizerProfileRepository,
                eventService,
                eventRepository,
                bookingRepository,
                staffAssignmentRepository,
                messagingTemplate
        );
        organizerId = UUID.randomUUID();
        attendeeId = UUID.randomUUID();
        strangerId = UUID.randomUUID();
        eventId = UUID.randomUUID();

        organizer = new User();
        organizer.setId(organizerId);
        organizer.setFullName("Abyssinia Events");
        organizer.setRole(UserRole.ORGANIZER);

        attendee = new User();
        attendee.setId(attendeeId);
        attendee.setFullName("Selam Tesfaye");
        attendee.setRole(UserRole.ATTENDEE);

        event = new Event();
        event.setId(eventId);
        event.setTitle("Addis Tech Expo");
        event.setOrganizer(organizer);
    }

    @Test
    void attendeeStartsConversationWithOrganizerAndSendsInitialMessage() {
        when(userRepository.findById(attendeeId)).thenReturn(Optional.of(attendee));
        when(userRepository.findById(organizerId)).thenReturn(Optional.of(organizer));
        when(eventService.loadEvent(eventId)).thenReturn(event);
        when(conversationRepository.findByOrganizerIdAndParticipantId(organizerId, attendeeId))
                .thenReturn(Optional.empty());
        when(conversationRepository.saveAndFlush(any())).thenAnswer(inv -> {
            ChatConversation c = inv.getArgument(0);
            if (c.getId() == null) {
                c.setId(UUID.randomUUID());
            }
            return c;
        });
        when(messageRepository.saveAndFlush(any())).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            if (m.getId() == null) {
                m.setId(UUID.randomUUID());
            }
            return m;
        });
        when(conversationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(messageRepository.countUnreadByConversationIds(any(), eq(attendeeId))).thenReturn(List.of());

        ChatConversationResponse res = chatService.startOrGetConversation(
                attendeeId,
                new StartChatRequest(organizerId, null, eventId, null, "Hello, is parking available?")
        );

        assertEquals(organizerId, res.otherPartyId());
        assertEquals("Abyssinia Events", res.otherPartyName());
        assertEquals("Addis Tech Expo", res.eventTitle());
        assertEquals("Hello, is parking available?", res.lastMessagePreview());
        verify(messagingTemplate).convertAndSend(
                eq("/topic/chat/user/" + organizerId),
                any(ChatService.ChatSignal.class)
        );
    }

    @Test
    void rejectsSelfChatAndNonOrganizerPair() {
        User staff = new User();
        staff.setId(strangerId);
        staff.setFullName("Gate Staff");
        staff.setRole(UserRole.EVENT_STAFF);

        when(userRepository.findById(attendeeId)).thenReturn(Optional.of(attendee));
        when(userRepository.findById(strangerId)).thenReturn(Optional.of(staff));

        assertThrows(BadRequestException.class, () ->
                chatService.startOrGetConversation(attendeeId, new StartChatRequest(attendeeId, null, null, null, null)));

        assertThrows(BadRequestException.class, () ->
                chatService.startOrGetConversation(attendeeId, new StartChatRequest(null, strangerId, null, null, null)));
    }

    @Test
    void enforcesMembershipOnMessagesAndDispatchesRealtimeUpdates() {
        UUID convId = UUID.randomUUID();
        ChatConversation conv = new ChatConversation();
        conv.setId(convId);
        conv.setOrganizer(organizer);
        conv.setParticipant(attendee);
        conv.setEvent(event);

        when(conversationRepository.findById(convId)).thenReturn(Optional.of(conv));
        when(userRepository.findById(organizerId)).thenReturn(Optional.of(organizer));
        when(messageRepository.saveAndFlush(any())).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(UUID.randomUUID());
            return m;
        });
        when(conversationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ChatMessageResponse sent = chatService.sendMessage(
                organizerId,
                convId,
                new SendChatMessageRequest("Yes, Gate B has free parking!")
        );
        assertTrue(sent.sentByMe());
        assertEquals("Yes, Gate B has free parking!", sent.content());
        verify(messagingTemplate, times(1)).convertAndSend(
                eq("/topic/chat/conversations/" + convId),
                any(ChatService.ChatSignal.class)
        );
        verify(messagingTemplate, times(1)).convertAndSend(
                eq("/topic/chat/user/" + attendeeId),
                any(ChatService.ChatSignal.class)
        );

        assertThrows(ForbiddenException.class, () ->
                chatService.getMessages(strangerId, convId, PageRequest.of(0, 20)));

        ChatMessage incoming = new ChatMessage();
        incoming.setId(UUID.randomUUID());
        incoming.setConversation(conv);
        incoming.setSender(organizer);
        incoming.setContent("Yes, Gate B has free parking!");
        when(messageRepository.markConversationRead(eq(convId), eq(attendeeId), any(Instant.class))).thenReturn(1);
        when(messageRepository.findByConversationIdOrderByCreatedAtAsc(convId, PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<>(List.of(incoming)));

        PagedResponse<ChatMessageResponse> readMsgs = chatService.getMessages(attendeeId, convId, PageRequest.of(0, 20));
        assertEquals(1, readMsgs.content().size());
        assertFalse(readMsgs.content().getFirst().sentByMe());
    }
}
