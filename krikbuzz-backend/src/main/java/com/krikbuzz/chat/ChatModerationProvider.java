package com.krikbuzz.chat;

public interface ChatModerationProvider {
    boolean isAllowed(String text);
}
