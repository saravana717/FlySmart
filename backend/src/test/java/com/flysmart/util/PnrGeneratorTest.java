package com.flysmart.util;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PnrGeneratorTest {

    private final PnrGenerator pnrGenerator = new PnrGenerator();

    @Test
    void shouldGenerateValidFormattedUniquePnrs() {
        Set<String> generated = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            String pnr = pnrGenerator.generate();
            assertThat(pnr).matches("^FS[A-HJ-NP-Z2-9]{6}$");
            generated.add(pnr);
        }
        assertThat(generated.size()).isGreaterThan(45);
    }
}
