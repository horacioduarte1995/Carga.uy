package uy.carga.business.detection;

/**
 * El "Generador de casos" del SAD (Fig. 7): recibe cada infracción que encontró el motor y abre
 * el caso de fiscalización si todavía no hay uno con la misma clave (AD-03). El caso y sus
 * estados son de CU_03.
 */
public interface CaseOpener {

    void open(Detection detection, Fact fact);
}
