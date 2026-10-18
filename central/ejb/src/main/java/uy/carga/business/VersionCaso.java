package uy.carga.business;

import uy.carga.domain.FiscalizacionException;

public final class VersionCaso {

    private VersionCaso() {
    }

    public static void exigir(Long leida, Long actual) throws FiscalizacionException {
        if (leida == null) {
            throw FiscalizacionException.datoInvalido("La versión es obligatoria.");
        }
        if (!leida.equals(actual)) {
            throw FiscalizacionException.conflictoVersion();
        }
    }
}
