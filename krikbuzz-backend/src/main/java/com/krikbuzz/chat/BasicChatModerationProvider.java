package com.krikbuzz.chat;

import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

@Component
public class BasicChatModerationProvider implements ChatModerationProvider {
    private static final Pattern ABUSIVE_LANGUAGE = Pattern.compile(
            "\\b(?:asshole|bastard|bitch|cunt|dick|fuck\\w*|shit\\w*)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern PERSONAL_DATA = Pattern.compile(
            "\\b[\\w.%+-]+@[\\w.-]+\\.[A-Za-z]{2,}\\b|(?<!\\d)(?:\\+?\\d{1,3}[\\s.-]?)?(?:\\(?\\d{3}\\)?[\\s.-]?)\\d{3}[\\s.-]?\\d{4}(?!\\d)");
    private static final Pattern THREAT = Pattern.compile(
            "\\b(?:i(?:'ll| will)|we(?:'ll| will))\\s+(?:kill|hurt|attack|beat)\\s+(?:you|him|her|them)\\b"
                    + "|\\bkill yourself\\b",
            Pattern.CASE_INSENSITIVE);

    @Override
    public boolean isAllowed(String text) {
        return !ABUSIVE_LANGUAGE.matcher(text).find()
                && !PERSONAL_DATA.matcher(text).find()
                && !THREAT.matcher(text).find();
    }
}
