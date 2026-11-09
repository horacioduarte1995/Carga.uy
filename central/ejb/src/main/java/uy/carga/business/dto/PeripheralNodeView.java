package uy.carga.business.dto;

public record PeripheralNodeView(
        Long id,
        String kind,
        String name,
        String baseUrl,
        String apiKey,
        boolean enabled) {
}
