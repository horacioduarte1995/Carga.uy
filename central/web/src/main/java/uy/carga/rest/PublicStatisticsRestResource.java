package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import uy.carga.business.PublicStatisticsLocal;

/**
 * Listados de información pública (letra, Frontoffice público, 3). No pide sesión.
 */
@Path("/public/statistics")
@Produces(MediaType.APPLICATION_JSON)
public class PublicStatisticsRestResource {

    @EJB
    private PublicStatisticsLocal statistics;

    @GET
    public Response list(@QueryParam("industry") String industry, @QueryParam("cargoType") String cargoType,
                         @QueryParam("period") String period) {
        return Response.ok(statistics.statistics(industry, cargoType, period)).build();
    }
}
