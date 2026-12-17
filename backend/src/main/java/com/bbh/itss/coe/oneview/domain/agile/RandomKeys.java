package com.bbh.itss.coe.oneview.domain.agile;

import lombok.NoArgsConstructor;

import java.util.Base64;
import java.util.random.RandomGenerator;

import static lombok.AccessLevel.PRIVATE;

@NoArgsConstructor(access = PRIVATE)
public final class RandomKeys {

    public static final int TOKEN_BYTES = 32;
    public static final String TOKEN_PATTERN = "^[A-Za-z0-9_-]{43}$";

    public static String token(RandomGenerator random) {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static long responseId(RandomGenerator random) {
        return random.nextLong(1, Long.MAX_VALUE);
    }
}
