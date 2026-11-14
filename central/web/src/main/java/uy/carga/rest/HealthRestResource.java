package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import uy.carga.business.HealthCheckLocal;

/**
 * Health de la aplicación (AC022). 200 si la base responde, 503 si no. No pide sesión:
 * AuthFilter deja pública toda /api. No mira el broker: una cola caída no se arregla
 * reiniciando el central.
 */
@Path("/health")
@Produces(MediaType.APPLICATION_JSON)
public class HealthRestResource {

    @EJB
    private HealthCheckLocal health;

    @GET
    public Response get() {
        boolean up = health.databaseUp();
        String status = up ? "UP" : "DOWN";
        Response.Status code = up ? Response.Status.OK : Response.Status.SERVICE_UNAVAILABLE;
        return Response.status(code).entity(new HealthBody(status)).build();
    }

    public record HealthBody(String status) {
    }
}
