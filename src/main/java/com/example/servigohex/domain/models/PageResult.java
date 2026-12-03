package com.example.servigohex.domain.models;

import java.util.List;

// Página de resultados sin depender de Spring Data (el dominio no conoce Page/Pageable).
public record PageResult<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
}
