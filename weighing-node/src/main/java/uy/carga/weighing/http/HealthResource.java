package uy.carga.weighing.http;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import org.jboss.resteasy.reactive.RestResponse;

/**
 * GET /health: 200 mientras el proceso responde, igual que el nodo de tracking. Con la falla
 * simulada prendida sigue respondiendo 200: lo que se cae es el sistema de balanzas, no el
 * nodo, y si el health fallara la plataforma lo reiniciaría sin arreglar nada.
 */
@Path("/health")
public class HealthResource {

    @GET
    public RestResponse<Void> health() {
        return RestResponse.ok();
    }
}
