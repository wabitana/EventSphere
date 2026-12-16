package com.eventsphere.eventsphere.chat.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.chat.dto.ChatContactResponse;
import com.eventsphere.eventsphere.chat.dto.ChatConversationResponse;
import com.eventsphere.eventsphere.chat.dto.ChatMessageResponse;
import com.eventsphere.eventsphere.chat.dto.ChatUnreadCountResponse;
import com.eventsphere.eventsphere.chat.dto.SendChatMessageRequest;
import com.eventsphere.eventsphere.chat.dto.StartChatRequest;
import com.eventsphere.eventsphere.chat.service.ChatService;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/chat")
@Tag(name = "Direct Chat", description = "Real-time direct messaging between Event Organizers and attendees, staff, or administrators")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping("/conversations")
    @Operation(summary = "List my direct chat conversations ordered by latest activity")
    public ResponseEntity<ApiResponse<PagedResponse<ChatConversationResponse>>> conversations(
            @PageableDefault(size = 50) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                chatService.listMyConversations(SecurityUtils.currentUserId(), pageable)
        ));
    }

    @PostMapping("/conversations/start")
    @Operation(summary = "Open an existing conversation or start a new chat with an organizer/participant")
    public ResponseEntity<ApiResponse<ChatConversationResponse>> startConversation(
            @Valid @RequestBody StartChatRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                chatService.startOrGetConversation(SecurityUtils.currentUserId(), request)
        ));
    }

    @GetMapping("/conversations/{conversationId}/messages")
    @Operation(summary = "List messages in a conversation and mark incoming messages as read")
    public ResponseEntity<ApiResponse<PagedResponse<ChatMessageResponse>>> messages(
            @PathVariable UUID conversationId,
            @PageableDefault(size = 100) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                chatService.getMessages(SecurityUtils.currentUserId(), conversationId, pageable)
        ));
    }

    @PostMapping("/conversations/{conversationId}/messages")
    @Operation(summary = "Send a message in a conversation with real-time WebSocket notification")
    public ResponseEntity<ApiResponse<ChatMessageResponse>> sendMessage(
            @PathVariable UUID conversationId,
            @Valid @RequestBody SendChatMessageRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Message sent",
                chatService.sendMessage(SecurityUtils.currentUserId(), conversationId, request)
        ));
    }

    @PostMapping("/conversations/{conversationId}/read")
    @Operation(summary = "Mark incoming messages in a conversation as read")
    public ResponseEntity<ApiResponse<Void>> markRead(@PathVariable UUID conversationId) {
        chatService.markRead(SecurityUtils.currentUserId(), conversationId);
        return ResponseEntity.ok(ApiResponse.ok("Marked as read", null));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Get total unread messages and conversations count for the current user")
    public ResponseEntity<ApiResponse<ChatUnreadCountResponse>> unreadCount() {
        return ResponseEntity.ok(ApiResponse.ok(
                chatService.getUnreadCount(SecurityUtils.currentUserId())
        ));
    }

    @GetMapping("/contacts")
    @Operation(summary = "List available organizers or event attendees/staff contacts to start a chat with")
    public ResponseEntity<ApiResponse<List<ChatContactResponse>>> contacts() {
        return ResponseEntity.ok(ApiResponse.ok(
                chatService.listAvailableContacts(SecurityUtils.currentUserId())
        ));
    }
}
