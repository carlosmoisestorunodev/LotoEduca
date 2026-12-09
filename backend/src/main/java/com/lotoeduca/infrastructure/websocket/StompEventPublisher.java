package com.lotoeduca.infrastructure.websocket;

import com.lotoeduca.domain.port.EventPublisher;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class StompEventPublisher implements EventPublisher {

    public static final String ROOM_TOPIC_PREFIX = "/topic/room/";
    public static final String USER_ERRORS_QUEUE = "/queue/errors";

    private final SimpMessagingTemplate messagingTemplate;

    public StompEventPublisher(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = Objects.requireNonNull(messagingTemplate, "messagingTemplate must not be null");
    }

    @Override
    public void publishToRoom(String roomCode, Object event) {
        messagingTemplate.convertAndSend(ROOM_TOPIC_PREFIX + roomCode, event);
    }

    @Override
    public void publishErrorToSession(String sessionId, Object errorEvent) {
        publishToSession(sessionId, USER_ERRORS_QUEUE, errorEvent);
    }

    @Override
    public void publishToSession(String sessionId, String queueDestination, Object event) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        messagingTemplate.convertAndSendToUser(
                sessionId,
                queueDestination,
                event,
                createSessionHeaders(sessionId)
        );
    }

    private static MessageHeaders createSessionHeaders(String sessionId) {
        SimpMessageHeaderAccessor headerAccessor = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
        headerAccessor.setSessionId(sessionId);
        headerAccessor.setLeaveMutable(true);
        return headerAccessor.getMessageHeaders();
    }
}
