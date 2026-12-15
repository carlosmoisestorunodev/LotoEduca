package com.lotoeduca.infrastructure.websocket;

import com.lotoeduca.application.usecase.HandleDisconnectUseCase;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.util.Objects;

@Component
public class WebSocketDisconnectListener {

    private final HandleDisconnectUseCase handleDisconnectUseCase;

    public WebSocketDisconnectListener(HandleDisconnectUseCase handleDisconnectUseCase) {
        this.handleDisconnectUseCase = Objects.requireNonNull(
                handleDisconnectUseCase,
                "handleDisconnectUseCase must not be null"
        );
    }

    @EventListener
    public void handleSessionDisconnect(SessionDisconnectEvent event) {
        if (event == null || event.getSessionId() == null) {
            return;
        }
        handleDisconnectUseCase.execute(event.getSessionId());
    }
}
