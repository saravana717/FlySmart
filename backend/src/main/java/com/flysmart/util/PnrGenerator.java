package com.flysmart.util;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Generates unique FlySmart PNR booking reference codes (e.g., FS7X9K2M).
 */
@Component
public class PnrGenerator {

    private static final String PREFIX = "FS";
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int RANDOM_LENGTH = 6;

    private final SecureRandom secureRandom = new SecureRandom();

    public String generate() {
        StringBuilder builder = new StringBuilder(PREFIX.length() + RANDOM_LENGTH);
        builder.append(PREFIX);
        for (int i = 0; i < RANDOM_LENGTH; i++) {
            builder.append(ALPHABET.charAt(secureRandom.nextInt(ALPHABET.length())));
        }
        return builder.toString();
    }
}
