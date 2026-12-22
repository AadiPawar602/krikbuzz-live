
package com.krikbuzz.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record PredictionRequest(

        @NotNull(message = "Innings is required") @Min(1) @Max(2) Integer innings,

        @NotNull(message = "Over number is required") @Min(1) @Max(20) Integer over,

        @NotBlank(message = "Prediction bucket is required") @Pattern(regexp = "0-5|6-10|11\\+", message = "Bucket must be 0-5, 6-10, or 11+") String bucket

) {
}
