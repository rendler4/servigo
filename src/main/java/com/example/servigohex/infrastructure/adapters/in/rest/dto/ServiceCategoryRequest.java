package com.example.servigohex.infrastructure.adapters.in.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ServiceCategoryRequest {

    @Schema(example = "Plomería")
    @NotBlank(message = "El nombre es obligatorio")
    private String name;

    @Schema(example = "Reparación de tuberías, fugas y grifería")
    private String description;
}
