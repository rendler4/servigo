package com.example.servigohex.infrastructure.adapters.in.rest.dto;

import com.example.servigohex.domain.enums.UserType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class RegisterRequest {

    @Schema(example = "luis.proveedor@servigo.co")
    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El correo no tiene un formato válido")
    private String email;

    @Schema(example = "secreto1")
    @NotBlank(message = "El password es obligatorio")
    @Size(min = 6, message = "El password debe tener al menos 6 caracteres")
    private String password;

    @Schema(example = "Luis Pérez")
    @NotBlank(message = "El nombre completo es obligatorio")
    private String fullName;

    @Schema(example = "3004445566")
    private String phone;

    @Schema(example = "PROVIDER")
    @NotNull(message = "El tipo de usuario es obligatorio (CLIENT o PROVIDER)")
    private UserType userType;
}
