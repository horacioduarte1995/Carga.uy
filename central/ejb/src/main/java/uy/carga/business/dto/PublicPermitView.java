package uy.carga.business.dto;

import java.util.List;

/**
 * Lo que una empresa cliente puede consultar sin autenticarse: una transportista y la vigencia
 * del PNC y la ITV de sus vehículos. {@code permitsCurrent} es true solo si hay vehículos y en
 * todos el PNC y la ITV siguen vigentes (al día o por vencer).
 */
public record PublicPermitView(
        String rut,
        String name,
        String publicName,
        String registrationNumber,
        boolean permitsCurrent,
        List<VehiclePermitView> vehicles) {
}
