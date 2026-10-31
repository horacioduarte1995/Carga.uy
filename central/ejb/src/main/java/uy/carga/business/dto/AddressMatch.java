package uy.carga.business.dto;

/** Una dirección que Nominatim encontró, para que el alta elija el punto y no el centro de la ciudad. */
public record AddressMatch(String label, double latitude, double longitude) {}
