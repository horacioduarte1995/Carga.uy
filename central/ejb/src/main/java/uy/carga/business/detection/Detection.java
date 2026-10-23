package uy.carga.business.detection;

/**
 * Infracción que encontró una regla: con esto se abre un caso de fiscalización. summary es la
 * evidencia que CUC-03 le muestra al funcionario y a la empresa junto con el descargo.
 */
public record Detection(String rule, DetectionKey key, String summary) {
}
