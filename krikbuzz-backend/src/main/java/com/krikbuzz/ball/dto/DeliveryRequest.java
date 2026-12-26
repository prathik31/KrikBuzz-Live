package com.krikbuzz.ball.dto;

import com.krikbuzz.common.enums.ExtraType;
import com.krikbuzz.common.enums.WicketType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record DeliveryRequest(
        @NotNull @Positive Long strikerId,
        @NotNull @Positive Long nonStrikerId,
        @NotNull @Positive Long bowlerId,
        @NotNull @PositiveOrZero Integer batsmanRuns,
        @NotNull @PositiveOrZero Integer extraRuns,
        @NotNull ExtraType extraType,
        @NotNull WicketType wicketType,
        @Positive Long wicketPlayerId,
        @Size(max = 500) String commentary
) {
}
