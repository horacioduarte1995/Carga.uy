package uy.carga.business.dto;

import java.util.List;

/**
 * RF-08: el panorama de permisos que ve el funcionario. Los totales son de todos los vehículos;
 * companies es una página de empresas (las que coinciden con la búsqueda, por nombre), y
 * matchingCompanies cuántas coinciden en total. Las cuentas las hace la base: con muchas empresas
 * no se traen sus vehículos.
 */
public record PermitOverview(
        Counts totals,
        List<CompanyRow> companies,
        long matchingCompanies,
        int page,
        int pageSize) {

    /**
     * Vehículos por su peor documento (PNC o ITV): withProblems, alguno vencido o sin fecha;
     * expiring, ninguno vencido pero alguno vence en los próximos 30 días; upToDate, el resto.
     */
    public record Counts(long vehicles, long upToDate, long expiring, long withProblems) {

        public static Counts of(long vehicles, long expiring, long withProblems) {
            return new Counts(vehicles, vehicles - expiring - withProblems, expiring, withProblems);
        }
    }

    /** name es el nombre público si lo tiene; si no, la razón social. */
    public record CompanyRow(Long companyId, String name, String rut, Counts counts) {
    }
}
