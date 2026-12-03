package com.example.servigohex.domain.models;

import com.example.servigohex.domain.enums.ServiceMode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GeoUtilsTest {

    @Test
    void distanciaKm_caliABogota_enLineaRectaEsAproximadamente307km() {
        double km = GeoUtils.distanciaKm(3.451647, -76.531985, 4.710989, -74.072092);

        assertThat(km).isBetween(302.0, 312.0);
    }

    @Test
    void distanciaKm_mismoPunto_esCero() {
        assertThat(GeoUtils.distanciaKm(3.45, -76.53, 3.45, -76.53)).isZero();
    }

    @Test
    void deltas_cubrenElRadioYSeEnsanchanEnLongitudLejosDelEcuador() {
        assertThat(GeoUtils.deltaLatitud(111.32)).isEqualTo(1.0);
        assertThat(GeoUtils.deltaLongitud(10, 60)).isGreaterThan(GeoUtils.deltaLongitud(10, 0));
        assertThat(GeoUtils.deltaLongitud(10, 90)).isEqualTo(180.0);
    }

    @Test
    void serviceMode_bothSeIncluyeEnAmbasModalidades() {
        assertThat(ServiceMode.BOTH.incluye(ServiceMode.IN_PERSON)).isTrue();
        assertThat(ServiceMode.BOTH.incluye(ServiceMode.AT_HOME)).isTrue();
        assertThat(ServiceMode.AT_HOME.incluye(ServiceMode.IN_PERSON)).isFalse();
    }
}
