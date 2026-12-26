package com.krikbuzz.prediction;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record PredictionRequest(
        @NotNull(message = "Innings is required")
        @Min(value = 1, message = "Innings must be at least 1") Integer innings,
        @NotNull(message = "Over is required")
        @Min(value = 1, message = "Over must be at least 1") Integer over,
        @NotBlank(message = "Bucket is required") String bucket
) {
}
