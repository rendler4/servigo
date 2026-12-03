package com.example.servigohex.domain.models;

import com.example.servigohex.domain.enums.ServiceMode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

// Filtros del catálogo (RF04). Todos opcionales salvo la paginación.
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ServiceSearchCriteria {

    private String text;
    private Long categoryId;
    private ServiceMode mode;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private String city;
    private int page;
    private int size;
}
