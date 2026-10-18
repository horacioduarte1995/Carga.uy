package uy.carga.domain;

/**
 * Códigos de error de CUC-03. El nombre del enum es el {@code codigo} del cuerpo HTTP.
 */
public enum CodigoFiscalizacion {
    NO_AUTENTICADO,
    NO_AUTORIZADO,
    CASO_NO_ENCONTRADO,
    DATO_INVALIDO,
    PLAZO_VENCIDO,
    ESTADO_INVALIDO,
    PLAZO_VIGENTE,
    CONFLICTO_VERSION
}
