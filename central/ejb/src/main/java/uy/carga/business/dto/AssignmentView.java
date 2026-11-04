package uy.carga.business.dto;

/**
 * Un usuario asociado por cédula (RF-07). pending: todavía no entró con gub.uy, y la asociación
 * se aplica en su primer ingreso. companyId vacío para un funcionario.
 */
public record AssignmentView(String nationalId, String name, String role, Long companyId, boolean pending) {
}
