package uy.carga.nodo.http;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import org.jboss.resteasy.reactive.RestResponse;

/**
 * GET /health: 200 mientras el proceso responde. No mira el broker a propósito: si el broker se
 * cae, el nodo sigue sano y contesta 503 a los lotes. Si el health dependiera del broker, la
 * plataforma reiniciaría el nodo por una falla que no es suya y no lo arreglaría.
 */
@Path("/health")
public class HealthResource {

    @GET
    public RestResponse<Void> health() {
        return RestResponse.ok();
    }
}
