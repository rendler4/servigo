package com.example.servigohex.infrastructure.adapters.in.rest.dto;

import com.example.servigohex.domain.enums.RequestStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// RF11: ACCEPTED o REJECTED desde PENDING; COMPLETED desde ACCEPTED.
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ChangeRequestStatusRequest {

    @Schema(example = "ACCEPTED", allowableValues = {"ACCEPTED", "REJECTED", "COMPLETED"})
    @NotNull(message = "El estado es obligatorio (ACCEPTED, REJECTED o COMPLETED)")
    private RequestStatus status;
}
