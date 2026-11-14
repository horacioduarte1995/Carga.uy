package uy.carga.business.dto;

/**
 * Perfil que ve el ciudadano responsable de su empresa. El RUT se muestra y este flujo no lo cambia.
 */
public record CompanyProfileView(
        Long id,
        String rut,
        String name,
        String publicName,
        String registrationNumber,
        String address) {
}
