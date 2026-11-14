package uy.carga.business;

import jakarta.ejb.Local;
import uy.carga.business.dto.PublicStatisticsView;

/** Listado público de estadísticas agregadas. No pide sesión. */
@Local
public interface PublicStatisticsLocal {

    /**
     * Sin filtros, agrupa por rubro y por tipo de carga. Con un filtro, el corte es ese rubro
     * y/o ese tipo de carga. industry y cargoType vacíos equivalen a no filtrar.
     */
    PublicStatisticsView statistics(String industry, String cargoType);
}
