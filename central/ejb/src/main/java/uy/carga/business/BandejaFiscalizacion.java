package uy.carga.business;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import uy.carga.domain.CasoFiscalizacion;
import uy.carga.domain.EstadoCasoFiscalizacion;
import uy.carga.domain.FechaNotificacionCaso;
import uy.carga.domain.PlazoDescargo;

/**
 * Casos que el funcionario puede resolver: {@code en_descargo}, y {@code notificada} con plazo vencido.
 * Orden por fecha de notificación ascendente. La fecha se lee solo por {@link FechaNotificacionCaso}.
 */
public final class BandejaFiscalizacion {

    private BandejaFiscalizacion() {
    }

    public static List<CasoFiscalizacion> seleccionar(List<CasoFiscalizacion> casos, int dias, LocalDate hoy) {
        return casos.stream()
                .filter(caso -> corresponde(caso, dias, hoy))
                .sorted(Comparator.comparing(FechaNotificacionCaso::de, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(CasoFiscalizacion::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    private static boolean corresponde(CasoFiscalizacion caso, int dias, LocalDate hoy) {
        if (caso.getEstado() == EstadoCasoFiscalizacion.EN_DESCARGO) {
            return true;
        }
        if (caso.getEstado() != EstadoCasoFiscalizacion.NOTIFICADA) {
            return false;
        }
        LocalDate fecha = FechaNotificacionCaso.de(caso);
        if (fecha == null) {
            return false;
        }
        return PlazoDescargo.vencido(fecha, dias, hoy);
    }
}
