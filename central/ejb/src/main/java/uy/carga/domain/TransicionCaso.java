package uy.carga.domain;

/**
 * Transiciones de CUC-03. {@code detectada → notificada} no está habilitada: la hace CUC-02.
 * El rol lo verifica el servicio; acá solo entran el estado y si el plazo sigue vigente.
 */
public final class TransicionCaso {

    private TransicionCaso() {
    }

    public static EstadoCasoFiscalizacion transicionar(
            EstadoCasoFiscalizacion origen,
            EstadoCasoFiscalizacion destino,
            boolean plazoVigente) throws FiscalizacionException {
        if (origen == null || destino == null) {
            throw new IllegalArgumentException("El estado es obligatorio.");
        }
        if (origen == EstadoCasoFiscalizacion.NOTIFICADA && destino == EstadoCasoFiscalizacion.EN_DESCARGO) {
            if (!plazoVigente) {
                throw FiscalizacionException.plazoVencido();
            }
            return destino;
        }
        if (esResolucion(destino)) {
            if (origen == EstadoCasoFiscalizacion.EN_DESCARGO) {
                return destino;
            }
            if (origen == EstadoCasoFiscalizacion.NOTIFICADA) {
                if (plazoVigente) {
                    throw FiscalizacionException.plazoVigente();
                }
                return destino;
            }
        }
        throw FiscalizacionException.estadoInvalido();
    }

    private static boolean esResolucion(EstadoCasoFiscalizacion destino) {
        return destino == EstadoCasoFiscalizacion.CONFIRMADA || destino == EstadoCasoFiscalizacion.DESESTIMADA;
    }
}
