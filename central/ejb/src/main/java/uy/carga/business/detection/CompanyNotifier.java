package uy.carga.business.detection;

import uy.carga.domain.InspectionCase;

/**
 * Avisa a la empresa transportista que se abrió un caso (CUC-02, paso 6; notifyCarrier en la
 * secuencia del SAD). Si lanza una excepción, el caso queda detectado y se vuelve a avisar cuando
 * se reprocese el mismo hecho.
 */
public interface CompanyNotifier {

    void notifyCompany(InspectionCase inspectionCase);
}
