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
import uy.carga.business.FiscalizacionServiceLocal;
import uy.carga.business.IdentidadActual;
import uy.carga.domain.DecisionResolucion;
import uy.carga.domain.FiscalizacionException;

@RequestScoped
@Path("/fiscalizacion")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class FiscalizacionRestResource {

    @EJB
    private FiscalizacionServiceLocal fiscalizacion;

    @Inject
    private IdentidadActual identidad;

    @POST
    @Path("/casos/{id}/descargo")
    public Response registrarDescargo(@PathParam("id") Long id, DescargoPedido pedido) {
        return ejecutar(() -> {
            if (pedido == null) {
                throw FiscalizacionException.datoInvalido("El pedido no tiene cuerpo.");
            }
            return Response.status(Response.Status.CREATED)
                    .entity(fiscalizacion.registrarDescargo(actor(), id, pedido.getTexto()))
                    .build();
        });
    }

    @GET
    @Path("/mis-casos")
    public Response listarMisCasos() {
        return ejecutar(() -> Response.ok(fiscalizacion.listarMisCasos(actor())).build());
    }

    @GET
    @Path("/mis-casos/{id}")
    public Response obtenerMiCaso(@PathParam("id") Long id) {
        return ejecutar(() -> Response.ok(fiscalizacion.obtenerMiCaso(actor(), id)).build());
    }

    @GET
    @Path("/bandeja")
    public Response obtenerBandeja() {
        return ejecutar(() -> Response.ok(fiscalizacion.obtenerBandeja(actor())).build());
    }

    @GET
    @Path("/casos/{id}")
    public Response obtenerCaso(@PathParam("id") Long id) {
        return ejecutar(() -> Response.ok(fiscalizacion.obtenerCaso(actor(), id)).build());
    }

    @POST
    @Path("/casos/{id}/resolucion")
    public Response resolverCaso(@PathParam("id") Long id, ResolucionPedido pedido) {
        return ejecutar(() -> {
            if (pedido == null) {
                throw FiscalizacionException.datoInvalido("El pedido no tiene cuerpo.");
            }
            return Response.ok(fiscalizacion.resolverCaso(
                            actor(), id, decision(pedido.getDecision()), pedido.getFundamento(), pedido.getVersion()))
                    .build();
        });
    }

    private Actor actor() throws FiscalizacionException {
        return identidad.actual();
    }

    private Response ejecutar(Llamada llamada) {
        try {
            return llamada.responder();
        } catch (FiscalizacionException ex) {
            return FiscalizacionRespuesta.error(ex);
        }
    }

    static DecisionResolucion decision(String valor) throws FiscalizacionException {
        if (valor == null || valor.isBlank()) {
            throw FiscalizacionException.datoInvalido("La decisión es obligatoria.");
        }
        try {
            return DecisionResolucion.valueOf(valor.trim());
        } catch (IllegalArgumentException ex) {
            throw FiscalizacionException.datoInvalido("La decisión tiene que ser CONFIRMAR o DESESTIMAR.");
        }
    }

    @FunctionalInterface
    private interface Llamada {
        Response responder() throws FiscalizacionException;
    }
}
