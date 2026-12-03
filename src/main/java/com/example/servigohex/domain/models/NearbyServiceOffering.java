package com.example.servigohex.domain.models;

// Resultado de la búsqueda en el mapa (RF05): el servicio y su distancia al punto buscado.
public record NearbyServiceOffering(ServiceOffering service, double distanceKm) {
}
