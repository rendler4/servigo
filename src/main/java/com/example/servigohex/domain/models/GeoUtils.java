package com.example.servigohex.domain.models;

/**
 * Cálculos geográficos para la búsqueda en el mapa. Usa la fórmula de
 * haversine sobre una Tierra esférica: suficiente para radios de pocos km.
 */
public final class GeoUtils {

    private static final double RADIO_TIERRA_KM = 6371.0;
    private static final double KM_POR_GRADO_LATITUD = 111.32;

    private GeoUtils() {
    }

    public static double distanciaKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * RADIO_TIERRA_KM * Math.asin(Math.sqrt(a));
    }

    // Grados de latitud que cubren radiusKm (para el filtro previo por caja en la BD).
    public static double deltaLatitud(double radiusKm) {
        return radiusKm / KM_POR_GRADO_LATITUD;
    }

    // Grados de longitud que cubren radiusKm a la latitud dada (se estrechan hacia los polos).
    public static double deltaLongitud(double radiusKm, double lat) {
        double cos = Math.cos(Math.toRadians(lat));
        return cos < 1e-6 ? 180.0 : radiusKm / (KM_POR_GRADO_LATITUD * cos);
    }
}
