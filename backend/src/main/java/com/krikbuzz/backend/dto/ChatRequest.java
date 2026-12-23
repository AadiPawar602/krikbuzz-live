
package com.krikbuzz.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(

        @NotBlank(message = "Chat message cannot be empty") @Size(max = 1000, message = "Chat message cannot exceed 1000 characters") String text

) {
}
