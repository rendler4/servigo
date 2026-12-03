package com.example.servigohex.infrastructure.adapters.in.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class LoginRequest {

    @Schema(example = "luis.proveedor@servigo.co")
    @NotBlank(message = "El correo es obligatorio")
    private String email;

    @Schema(example = "secreto1")
    @NotBlank(message = "El password es obligatorio")
    private String password;
}
