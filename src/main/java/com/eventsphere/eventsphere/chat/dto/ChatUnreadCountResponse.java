package com.eventsphere.eventsphere.chat.dto;

public record ChatUnreadCountResponse(
        long unreadMessages,
        long unreadConversations
) {
}
