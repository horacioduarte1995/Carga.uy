package uy.carga.business.dto;

/**
 * Empresa transportista que ve el funcionario (RF-07). name es la razón social y
 * registrationNumber el Nro. de empresa.
 */
public record CompanyView(
        Long id,
        String rut,
        String name,
        String publicName,
        String registrationNumber,
        String address) {
}
