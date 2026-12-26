package com.krikbuzz.player.dto;

import com.krikbuzz.common.enums.PlayerRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PlayerRequest(
        @NotBlank @Size(max = 120) String fullName,
        @NotBlank @Size(max = 100) String country,
        @NotNull PlayerRole role,
        @Size(max = 80) String battingStyle,
        @Size(max = 80) String bowlingStyle,
        @Positive Integer jerseyNumber,
        @NotNull @Positive Long teamId
) {
}
