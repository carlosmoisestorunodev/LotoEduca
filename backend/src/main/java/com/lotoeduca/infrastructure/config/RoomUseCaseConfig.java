package com.lotoeduca.infrastructure.config;

import com.lotoeduca.application.usecase.CreateRoomUseCase;
import com.lotoeduca.application.usecase.JoinRoomUseCase;
import com.lotoeduca.application.usecase.UpdateRoomConfigUseCase;
import com.lotoeduca.domain.model.RoomCodeGenerator;
import com.lotoeduca.domain.port.DeckProvider;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;
import com.lotoeduca.domain.service.BoardGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RoomUseCaseConfig {

    @Bean
    public RoomCodeGenerator roomCodeGenerator() {
        return new RoomCodeGenerator();
    }

    @Bean
    public BoardGenerator boardGenerator() {
        return new BoardGenerator();
    }

    @Bean
    public CreateRoomUseCase createRoomUseCase(
            RoomRepository roomRepository,
            EventPublisher eventPublisher,
            RoomCodeGenerator roomCodeGenerator,
            DeckProvider deckProvider
    ) {
        return new CreateRoomUseCase(roomRepository, eventPublisher, roomCodeGenerator, deckProvider);
    }

    @Bean
    public JoinRoomUseCase joinRoomUseCase(
            RoomRepository roomRepository,
            EventPublisher eventPublisher
    ) {
        return new JoinRoomUseCase(roomRepository, eventPublisher);
    }

    @Bean
    public UpdateRoomConfigUseCase updateRoomConfigUseCase(
            RoomRepository roomRepository,
            EventPublisher eventPublisher,
            DeckProvider deckProvider
    ) {
        return new UpdateRoomConfigUseCase(roomRepository, eventPublisher, deckProvider);
    }
}
