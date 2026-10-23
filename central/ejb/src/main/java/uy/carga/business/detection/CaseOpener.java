package uy.carga.business.detection;

import uy.carga.domain.Vehicle;

/**
 * El "Generador de casos" del SAD (Fig. 7): recibe cada infracción que encontró el motor, abre
 * el caso de fiscalización si todavía no hay uno con la misma clave (AD-03) y lo notifica a la
 * empresa del vehículo. El caso y sus estados son de CU_03.
 *
 * Cada llamada es independiente: si una falla, quien llama sigue con las demás infracciones del
 * mismo hecho.
 */
public interface CaseOpener {

    void open(Detection detection, Fact fact, Vehicle vehicle);
}
