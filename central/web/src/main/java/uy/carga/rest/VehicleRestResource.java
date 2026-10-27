package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import uy.carga.business.Actor;
import uy.carga.business.VehicleServiceBean;
import uy.carga.business.VehicleServiceLocal;
import uy.carga.business.dto.VehicleData;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.mock.SessionUser;

/**
 * ABM de vehículos del ciudadano responsable de la empresa.
 * La sesión la mira el recurso porque {@code AuthFilter} deja pública toda {@code /api}.
 */
@Path("/vehicles")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class VehicleRestResource {

    @EJB
    private VehicleServiceLocal vehicles;

    @GET
    public Response list(@Context HttpServletRequest request) {
        Actor actor = actor(request);
        if (actor == null) {
            return unauthenticated();
        }
        try {
            return Response.ok(vehicles.list(actor)).build();
        } catch (AccessDeniedException e) {
            return forbidden(e);
        }
    }

    @GET
    @Path("/{id}")
    public Response get(@PathParam("id") Long id, @Context HttpServletRequest request) {
        return call(request, actor -> Response.ok(vehicles.get(actor, id)).build());
    }

    @POST
    public Response create(VehicleData data, @Context HttpServletRequest request) {
        return call(request, actor -> Response.status(Response.Status.CREATED).entity(vehicles.create(actor, data)).build());
    }

    @PUT
    @Path("/{id}")
    public Response update(@PathParam("id") Long id, VehicleData data, @Context HttpServletRequest request) {
        return call(request, actor -> Response.ok(vehicles.update(actor, id, data)).build());
    }

    @DELETE
    @Path("/{id}")
    public Response delete(@PathParam("id") Long id, @Context HttpServletRequest request) {
        return call(request, actor -> {
            vehicles.delete(actor, id);
            return Response.noContent().build();
        });
    }

    private Response call(HttpServletRequest request, Call call) {
        Actor actor = actor(request);
        if (actor == null) {
            return unauthenticated();
        }
        try {
            return call.run(actor);
        } catch (AccessDeniedException e) {
            return forbidden(e);
        } catch (BusinessException e) {
            if (VehicleServiceBean.NOT_FOUND.equals(e.getMessage())) {
                return error(Response.Status.NOT_FOUND, "VEHICULO_NO_ENCONTRADO", e.getMessage());
            }
            if (e.getMessage() != null && e.getMessage().contains("no se puede dar de baja")) {
                return error(Response.Status.CONFLICT, "VEHICULO_EN_USO", e.getMessage());
            }
            return error(Response.Status.BAD_REQUEST, InspectionErrorCode.DATO_INVALIDO.name(), e.getMessage());
        }
    }

    private static Actor actor(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        SessionUser user = session == null ? null : (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        return InspectionIdentity.from(user);
    }

    private static Response unauthenticated() {
        return error(Response.Status.UNAUTHORIZED, InspectionErrorCode.NO_AUTENTICADO.name(), "Sesion requerida.");
    }

    private static Response forbidden(AccessDeniedException e) {
        return error(Response.Status.FORBIDDEN, InspectionErrorCode.NO_AUTORIZADO.name(), e.getMessage());
    }

    private static Response error(Response.Status status, String codigo, String mensaje) {
        InspectionError body = new InspectionError();
        body.setCodigo(codigo);
        body.setMensaje(mensaje);
        return Response.status(status).type(MediaType.APPLICATION_JSON).entity(body).build();
    }

    @FunctionalInterface
    private interface Call {
        Response run(Actor actor) throws AccessDeniedException, BusinessException;
    }
}
