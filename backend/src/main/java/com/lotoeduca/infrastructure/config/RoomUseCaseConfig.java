package com.lotoeduca.infrastructure.config;

import com.lotoeduca.application.usecase.CreateRoomUseCase;
import com.lotoeduca.application.usecase.JoinRoomUseCase;
import com.lotoeduca.application.usecase.UpdateRoomConfigUseCase;
import com.lotoeduca.domain.model.RoomCodeGenerator;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RoomUseCaseConfig {

    @Bean
    public RoomCodeGenerator roomCodeGenerator() {
        return new RoomCodeGenerator();
    }

    @Bean
    public CreateRoomUseCase createRoomUseCase(
            RoomRepository roomRepository,
            EventPublisher eventPublisher,
            RoomCodeGenerator roomCodeGenerator
    ) {
        return new CreateRoomUseCase(roomRepository, eventPublisher, roomCodeGenerator);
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
            EventPublisher eventPublisher
    ) {
        return new UpdateRoomConfigUseCase(roomRepository, eventPublisher);
    }
}
