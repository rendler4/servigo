package com.example.servigohex.infrastructure.adapters.in.rest.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;

// RF09. La duración y el proveedor se toman del servicio, no del cliente.
@Data
@AllArgsConstructor
@NoArgsConstructor
public class CreateServiceRequestRequest {

    @NotNull(message = "El servicio es obligatorio")
    private Long serviceId;

    @NotNull(message = "La fecha es obligatoria (yyyy-MM-dd)")
    private LocalDate requestedDate;

    @NotNull(message = "La hora es obligatoria (HH:mm)")
    private LocalTime requestedTime;

    @Size(max = 500, message = "El mensaje admite máximo 500 caracteres")
    private String message;
}
