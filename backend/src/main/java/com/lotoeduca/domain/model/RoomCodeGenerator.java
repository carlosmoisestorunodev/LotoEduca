package com.lotoeduca.domain.model;

import java.security.SecureRandom;
import java.util.Objects;

public class RoomCodeGenerator {

    public static final int CODE_LENGTH = 6;
    /**
     * Uppercase alphanumeric alphabet excluding visually ambiguous characters (O, 0, I, 1, L).
     */
    public static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

    private final SecureRandom random;

    public RoomCodeGenerator() {
        this(new SecureRandom());
    }

    public RoomCodeGenerator(SecureRandom random) {
        this.random = Objects.requireNonNull(random, "random must not be null");
    }

    public String generate() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            int index = random.nextInt(ALPHABET.length());
            code.append(ALPHABET.charAt(index));
        }
        return code.toString();
    }

    public static boolean isValid(String roomCode) {
        if (roomCode == null || roomCode.length() != CODE_LENGTH) {
            return false;
        }
        for (int i = 0; i < roomCode.length(); i++) {
            if (ALPHABET.indexOf(roomCode.charAt(i)) < 0) {
                return false;
            }
        }
        return true;
    }
}
