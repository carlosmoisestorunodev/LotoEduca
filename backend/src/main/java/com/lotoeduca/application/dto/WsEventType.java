package com.lotoeduca.application.dto;

public final class WsEventType {

    public static final String ROOM_STATE_UPDATED = "ROOM_STATE_UPDATED";
    public static final String GAME_COUNTDOWN = "GAME_COUNTDOWN";
    public static final String BOARD_ASSIGNED = "BOARD_ASSIGNED";
    public static final String CARD_CALLED = "CARD_CALLED";
    public static final String CELL_MARKED = "CELL_MARKED";
    public static final String GAME_OVER = "GAME_OVER";
    public static final String ERROR = "ERROR";

    private WsEventType() {
    }
}
