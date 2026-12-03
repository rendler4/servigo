package com.example.servigohex.domain.models;

import com.example.servigohex.domain.enums.RequestStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class ServiceRequestDomainTest {

    private static ServiceRequest cita(String hora, int minutos) {
        return ServiceRequest.builder().requestedDate(LocalDate.of(2026, 12, 7))
                .requestedTime(LocalTime.parse(hora)).durationMinutes(minutos).build();
    }

    @Test
    void seTraslapaCon_detectaCrucesParcialesYContenidos() {
        assertThat(cita("09:00", 90).seTraslapaCon(cita("10:00", 30))).isTrue();
        assertThat(cita("09:00", 180).seTraslapaCon(cita("10:00", 30))).isTrue();
        assertThat(cita("10:00", 30).seTraslapaCon(cita("09:00", 90))).isTrue();
    }

    @Test
    void seTraslapaCon_citasConsecutivasNoSeCruzan() {
        assertThat(cita("09:00", 60).seTraslapaCon(cita("10:00", 60))).isFalse();
        assertThat(cita("10:00", 60).seTraslapaCon(cita("09:00", 60))).isFalse();
    }

    @Test
    void transicionesDeEstado() {
        assertThat(RequestStatus.PENDING.puedeCambiarA(RequestStatus.ACCEPTED)).isTrue();
        assertThat(RequestStatus.PENDING.puedeCambiarA(RequestStatus.REJECTED)).isTrue();
        assertThat(RequestStatus.PENDING.puedeCambiarA(RequestStatus.COMPLETED)).isFalse();
        assertThat(RequestStatus.ACCEPTED.puedeCambiarA(RequestStatus.COMPLETED)).isTrue();
        assertThat(RequestStatus.ACCEPTED.puedeCambiarA(RequestStatus.REJECTED)).isFalse();
        assertThat(RequestStatus.REJECTED.puedeCambiarA(RequestStatus.ACCEPTED)).isFalse();
        assertThat(RequestStatus.COMPLETED.puedeCambiarA(RequestStatus.ACCEPTED)).isFalse();
    }

    @Test
    void soloAceptadasYCompletadasOcupanAgenda() {
        assertThat(RequestStatus.ACCEPTED.ocupaAgenda()).isTrue();
        assertThat(RequestStatus.COMPLETED.ocupaAgenda()).isTrue();
        assertThat(RequestStatus.PENDING.ocupaAgenda()).isFalse();
        assertThat(RequestStatus.REJECTED.ocupaAgenda()).isFalse();
    }
}
