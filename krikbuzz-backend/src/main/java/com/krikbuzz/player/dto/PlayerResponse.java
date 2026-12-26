package com.krikbuzz.player.dto;

import com.krikbuzz.common.enums.PlayerRole;

import java.time.LocalDateTime;

public record PlayerResponse(
        Long id,
        String fullName,
        String country,
        PlayerRole role,
        String battingStyle,
        String bowlingStyle,
        Integer jerseyNumber,
        Long teamId,
        String teamName,
        LocalDateTime createdAt,
        boolean archived
) {
}
