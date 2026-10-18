package uy.carga.persistence;

import jakarta.ejb.Local;

@Local
public interface ParametroFiscalizacionDaoLocal {

    /**
     * Días corridos del plazo de descargo, leídos de la base en cada llamada.
     * {@code null} si todavía no hay fila de parámetros.
     */
    Integer plazoDescargoDias();
}
