package uy.carga.business;

import org.junit.jupiter.api.Test;
import uy.carga.domain.CasoFiscalizacion;
import uy.carga.domain.EstadoCasoFiscalizacion;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BandejaFiscalizacionTest {

    private static final LocalDate HOY = LocalDate.of(2026, 10, 12);
    private static final int DIAS = 10;

    @Test
    void entranEnDescargoYNotificadaConPlazoVencidoOrdenadasPorFecha() {
        CasoFiscalizacion notificadaVencida = caso(1L, EstadoCasoFiscalizacion.NOTIFICADA, LocalDate.of(2026, 10, 1));
        CasoFiscalizacion notificadaVigente = caso(2L, EstadoCasoFiscalizacion.NOTIFICADA, LocalDate.of(2026, 10, 2));
        CasoFiscalizacion enDescargo = caso(3L, EstadoCasoFiscalizacion.EN_DESCARGO, LocalDate.of(2026, 10, 5));
        CasoFiscalizacion sinFecha = caso(4L, EstadoCasoFiscalizacion.EN_DESCARGO, null);
        CasoFiscalizacion notificadaSinFecha = caso(5L, EstadoCasoFiscalizacion.NOTIFICADA, null);
        CasoFiscalizacion confirmada = caso(6L, EstadoCasoFiscalizacion.CONFIRMADA, LocalDate.of(2026, 10, 1));
        CasoFiscalizacion detectada = caso(7L, EstadoCasoFiscalizacion.DETECTADA, null);

        List<CasoFiscalizacion> bandeja = BandejaFiscalizacion.seleccionar(
                List.of(sinFecha, confirmada, enDescargo, notificadaVigente, detectada, notificadaSinFecha, notificadaVencida),
                DIAS,
                HOY);

        assertEquals(List.of(1L, 3L, 4L), bandeja.stream().map(CasoFiscalizacion::getId).toList());
    }

    private static CasoFiscalizacion caso(Long id, EstadoCasoFiscalizacion estado, LocalDate fecha) {
        CasoFiscalizacion caso = new CasoFiscalizacion();
        caso.setId(id);
        caso.setEstado(estado);
        caso.setFechaNotificacion(fecha);
        return caso;
    }
}
