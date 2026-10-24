package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import uy.carga.business.Actor;
import uy.carga.business.InspectionServiceLocal;
import uy.carga.business.CurrentIdentity;
import uy.carga.domain.ResolutionDecision;
import uy.carga.domain.InspectionException;

@RequestScoped
@Path("/inspection")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class InspectionRestResource {

    @EJB
    private InspectionServiceLocal inspection;

    @Inject
    private CurrentIdentity identity;

    @POST
    @Path("/cases/{id}/defense")
    public Response registerDefense(@PathParam("id") Long id, DefenseRequest pedido) {
        return execute(() -> {
            if (pedido == null) {
                throw InspectionException.invalidData("El pedido no tiene cuerpo.");
            }
            return Response.status(Response.Status.CREATED)
                    .entity(inspection.registerDefense(actor(), id, pedido.getTexto()))
                    .build();
        });
    }

    @GET
    @Path("/my-cases")
    public Response listMyCases() {
        return execute(() -> Response.ok(inspection.listMyCases(actor())).build());
    }

    @GET
    @Path("/my-cases/{id}")
    public Response getMyCase(@PathParam("id") Long id) {
        return execute(() -> Response.ok(inspection.getMyCase(actor(), id)).build());
    }

    @GET
    @Path("/inbox")
    public Response getInbox() {
        return execute(() -> Response.ok(inspection.getInbox(actor())).build());
    }

    @GET
    @Path("/cases/{id}")
    public Response getCase(@PathParam("id") Long id) {
        return execute(() -> Response.ok(inspection.getCase(actor(), id)).build());
    }

    @POST
    @Path("/cases/{id}/resolution")
    public Response resolveCase(@PathParam("id") Long id, ResolutionRequest pedido) {
        return execute(() -> {
            if (pedido == null) {
                throw InspectionException.invalidData("El pedido no tiene cuerpo.");
            }
            return Response.ok(inspection.resolveCase(
                            actor(), id, decision(pedido.getDecision()), pedido.getFundamento(), pedido.getVersion()))
                    .build();
        });
    }

    private Actor actor() throws InspectionException {
        return identity.current();
    }

    private Response execute(Call llamada) {
        try {
            return llamada.respond();
        } catch (InspectionException ex) {
            return InspectionResponse.error(ex);
        }
    }

    public static ResolutionDecision decision(String valor) throws InspectionException {
        if (valor == null || valor.isBlank()) {
            throw InspectionException.invalidData("La decisión es obligatoria.");
        }
        try {
            return ResolutionDecision.valueOf(valor.trim());
        } catch (IllegalArgumentException ex) {
            throw InspectionException.invalidData("La decisión tiene que ser CONFIRMAR o DESESTIMAR.");
        }
    }

    @FunctionalInterface
    private interface Call {
        Response respond() throws InspectionException;
    }
}
