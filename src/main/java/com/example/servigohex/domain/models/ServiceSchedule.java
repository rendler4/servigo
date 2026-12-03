package com.example.servigohex.domain.models;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

// Horario de atención de un servicio. dayOfWeek: 0 = domingo ... 6 = sábado.
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ServiceSchedule {

    private Long id;
    private Integer dayOfWeek;
    private LocalTime startTime;
    private LocalTime endTime;
}
