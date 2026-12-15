package com.lotoeduca.infrastructure.scheduler;

import com.lotoeduca.domain.port.RoomSchedulerPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

@Component
public class SpringRoomScheduler implements RoomSchedulerPort {

    private static final Logger log = LoggerFactory.getLogger(SpringRoomScheduler.class);

    private final TaskScheduler taskScheduler;
    private final ConcurrentHashMap<String, ScheduledFuture<?>> activeTasks = new ConcurrentHashMap<>();

    public SpringRoomScheduler(@Qualifier("dealerTaskScheduler") TaskScheduler taskScheduler) {
        this.taskScheduler = Objects.requireNonNull(taskScheduler, "taskScheduler must not be null");
    }

    @Override
    public void scheduleOneShot(String roomCode, long delayMs, Runnable task) {
        Objects.requireNonNull(task, "task must not be null");
        String key = normalize(roomCode);
        cancel(key);

        ScheduledFuture<?> future = taskScheduler.schedule(
                wrapSafely(key, task),
                Instant.now().plusMillis(Math.max(0L, delayMs))
        );
        ScheduledFuture<?> previous = activeTasks.put(key, future);
        if (previous != null) {
            previous.cancel(false);
        }
    }

    @Override
    public void scheduleAtFixedRate(String roomCode, long intervalSeconds, Runnable task) {
        Objects.requireNonNull(task, "task must not be null");
        if (intervalSeconds <= 0) {
            throw new IllegalArgumentException("intervalSeconds must be positive, got: " + intervalSeconds);
        }
        String key = normalize(roomCode);
        cancel(key);

        ScheduledFuture<?> future = taskScheduler.scheduleAtFixedRate(
                wrapSafely(key, task),
                Duration.ofSeconds(intervalSeconds)
        );
        ScheduledFuture<?> previous = activeTasks.put(key, future);
        if (previous != null) {
            previous.cancel(false);
        }
    }

    @Override
    public void cancel(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            return;
        }
        String key = normalize(roomCode);
        ScheduledFuture<?> existing = activeTasks.remove(key);
        if (existing != null) {
            existing.cancel(false);
        }
    }

    int getActiveTaskCount() {
        return activeTasks.size();
    }

    private Runnable wrapSafely(String roomCode, Runnable task) {
        return () -> {
            try {
                task.run();
            } catch (Exception ex) {
                log.error("Unhandled exception in scheduled task for room {}", roomCode, ex);
            }
        };
    }

    private static String normalize(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            throw new IllegalArgumentException("roomCode must not be blank");
        }
        return roomCode.trim().toUpperCase(Locale.ROOT);
    }
}
