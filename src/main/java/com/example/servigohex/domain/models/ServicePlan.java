package com.example.servigohex.domain.models;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

// Plan por niveles de un servicio (Básico, Premium...). Precio en COP.
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ServicePlan {

    private Long id;
    private String name;
    private String description;
    private BigDecimal price;
}
