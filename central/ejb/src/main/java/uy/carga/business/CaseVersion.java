package uy.carga.business;

import uy.carga.domain.InspectionException;

public final class CaseVersion {

    private CaseVersion() {
    }

    public static void require(Long leida, Long current) throws InspectionException {
        if (leida == null) {
            throw InspectionException.invalidData("La versión es obligatoria.");
        }
        if (!leida.equals(current)) {
            throw InspectionException.versionConflict();
        }
    }
}
