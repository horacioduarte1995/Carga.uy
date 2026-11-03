package uy.carga.persistence;

import jakarta.ejb.Local;
import java.time.LocalDate;
import java.util.List;
import uy.carga.business.dto.Granularity;
import uy.carga.business.dto.ReportFilter;
import uy.carga.business.dto.ReportSummary;

/** Consultas de solo lectura del reporte de indicadores (RF-11). */
@Local
public interface ReportDaoLocal {

    /** Vehículos con PNC e ITV vigentes en today, y empresas con al menos uno. */
    ReportSummary.EnabledTotals enabledTotals(LocalDate today);

    /**
     * Igual que {@link #enabledTotals(LocalDate)}. Si companyId no es null, vehicleRows queda solo
     * con esa empresa. Los totales y companyRows siguen siendo los de todas.
     */
    ReportSummary.EnabledTotals enabledTotals(LocalDate today, Long companyId);

    List<ReportSummary.TripsInPeriod> tripsByPeriod(ReportFilter filter, Granularity granularity);

    List<ReportSummary.IndustryVolume> volumeByIndustry(ReportFilter filter);

    ReportSummary.Infractions infractions(ReportFilter filter);
}
