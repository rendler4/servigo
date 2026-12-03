package com.example.servigohex.infrastructure.adapters.in.rest.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ServicePlanRequest {

    @NotBlank(message = "El nombre del plan es obligatorio")
    @Size(max = 80, message = "El nombre del plan admite máximo 80 caracteres")
    private String name;

    private String description;

    @NotNull(message = "El precio del plan es obligatorio")
    @DecimalMin(value = "0.01", message = "El precio del plan debe ser mayor que 0")
    @Digits(integer = 10, fraction = 2, message = "El precio admite máximo 10 enteros y 2 decimales")
    private BigDecimal price;
}
