package uy.carga.business;

import jakarta.ejb.Local;
import uy.carga.business.dto.PublicStatisticsView;

/** Listado público de estadísticas agregadas. No pide sesión. */
@Local
public interface PublicStatisticsLocal {

    /**
     * Sin filtros, agrupa por rubro y por tipo de carga. Con un filtro, el corte es ese rubro
     * y/o ese tipo de carga. industry, cargoType y period vacíos equivalen a no filtrar el
     * rubro ni el tipo, y el período queda en los últimos 12 meses.
     */
    PublicStatisticsView statistics(String industry, String cargoType, String period);
}
