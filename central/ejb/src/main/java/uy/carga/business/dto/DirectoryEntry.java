package uy.carga.business.dto;

/**
 * Una persona que entra con gub.uy, o una cédula con rol pendiente. role vacío: entró y nadie
 * le asignó rol. pending: todavía no entró, y el rol se aplica en el primer ingreso.
 */
public record DirectoryEntry(String nationalId, String name, String role, Long companyId, String companyName,
                             boolean pending) {
}
