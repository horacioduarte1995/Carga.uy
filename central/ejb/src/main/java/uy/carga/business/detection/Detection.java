package uy.carga.business.detection;

/**
 * Infracción que encontró una regla: con esto se abre un caso de fiscalización. summary es la
 * evidencia que CUC-03 le muestra al funcionario y a la empresa junto con el descargo.
 *
 * waybillId es la Guía solo cuando la regla la conoce con certeza (desvío de ruta). En las demás
 * es null y el generador de casos la busca.
 */
public record Detection(String rule, DetectionKey key, String summary, Long waybillId) {

    public Detection(String rule, DetectionKey key, String summary) {
        this(rule, key, summary, null);
    }
}
