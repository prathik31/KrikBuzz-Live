package com.krikbuzz.chat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BasicChatModerationProviderTest {
    private final BasicChatModerationProvider moderation = new BasicChatModerationProvider();

    @Test
    void allowsOrdinaryMatchChat() {
        assertTrue(moderation.isAllowed("India needs 40 runs from 24 balls!"));
    }

    @Test
    void rejectsAbusiveLanguageThreatsAndPersonalContactDetails() {
        assertFalse(moderation.isAllowed("You are an asshole"));
        assertFalse(moderation.isAllowed("I will hurt you"));
        assertFalse(moderation.isAllowed("Email me at fan@example.com"));
    }
}
