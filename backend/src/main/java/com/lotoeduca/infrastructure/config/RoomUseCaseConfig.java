package com.lotoeduca.infrastructure.config;

import com.lotoeduca.application.usecase.CreateRoomUseCase;
import com.lotoeduca.application.usecase.DealNextCardUseCase;
import com.lotoeduca.application.usecase.HandleDisconnectUseCase;
import com.lotoeduca.application.usecase.JoinRoomUseCase;
import com.lotoeduca.application.usecase.LeaveRoomUseCase;
import com.lotoeduca.application.usecase.MarkCellUseCase;
import com.lotoeduca.application.usecase.RequestRematchUseCase;
import com.lotoeduca.application.usecase.StartGameUseCase;
import com.lotoeduca.application.usecase.UpdateRoomConfigUseCase;
import com.lotoeduca.domain.model.RoomCodeGenerator;
import com.lotoeduca.domain.port.DeckProvider;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;
import com.lotoeduca.domain.port.RoomSchedulerPort;
import com.lotoeduca.domain.service.BoardGenerator;
import com.lotoeduca.domain.service.WinConditionValidator;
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
    public WinConditionValidator winConditionValidator() {
        return new WinConditionValidator();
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

    @Bean
    public DealNextCardUseCase dealNextCardUseCase(
            RoomRepository roomRepository,
            EventPublisher eventPublisher,
            RoomSchedulerPort roomSchedulerPort
    ) {
        return new DealNextCardUseCase(roomRepository, eventPublisher, roomSchedulerPort);
    }

    @Bean
    public StartGameUseCase startGameUseCase(
            RoomRepository roomRepository,
            DeckProvider deckProvider,
            BoardGenerator boardGenerator,
            EventPublisher eventPublisher,
            RoomSchedulerPort roomSchedulerPort,
            DealNextCardUseCase dealNextCardUseCase
    ) {
        return new StartGameUseCase(
                roomRepository,
                deckProvider,
                boardGenerator,
                eventPublisher,
                roomSchedulerPort,
                dealNextCardUseCase
        );
    }

    @Bean
    public MarkCellUseCase markCellUseCase(
            RoomRepository roomRepository,
            EventPublisher eventPublisher,
            RoomSchedulerPort roomSchedulerPort,
            WinConditionValidator winConditionValidator
    ) {
        return new MarkCellUseCase(
                roomRepository,
                eventPublisher,
                roomSchedulerPort,
                winConditionValidator
        );
    }

    @Bean
    public HandleDisconnectUseCase handleDisconnectUseCase(
            RoomRepository roomRepository,
            EventPublisher eventPublisher,
            RoomSchedulerPort roomSchedulerPort
    ) {
        return new HandleDisconnectUseCase(
                roomRepository,
                eventPublisher,
                roomSchedulerPort
        );
    }

    @Bean
    public RequestRematchUseCase requestRematchUseCase(
            RoomRepository roomRepository,
            EventPublisher eventPublisher
    ) {
        return new RequestRematchUseCase(roomRepository, eventPublisher);
    }

    @Bean
    public LeaveRoomUseCase leaveRoomUseCase(
            RoomRepository roomRepository,
            EventPublisher eventPublisher,
            RoomSchedulerPort roomSchedulerPort
    ) {
        return new LeaveRoomUseCase(roomRepository, eventPublisher, roomSchedulerPort);
    }
}
