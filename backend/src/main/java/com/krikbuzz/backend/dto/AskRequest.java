package com.krikbuzz.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AskRequest(

        @NotBlank(message = "Question cannot be empty") @Size(max = 500, message = "Question cannot exceed 500 characters") String question

) {
}