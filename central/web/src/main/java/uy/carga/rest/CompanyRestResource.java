package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import uy.carga.business.Actor;
import uy.carga.business.CompanyProfileServiceLocal;
import uy.carga.business.dto.CompanyProfileData;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.mock.SessionUser;

/**
 * Perfil de la empresa del ciudadano responsable.
 * La sesión la mira el recurso porque {@code AuthFilter} deja pública toda {@code /api}.
 * El rol y la empresa los verifica el servicio (AD-05): el Actor sale de la sesión, no del body.
 */
@Path("/company")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CompanyRestResource {

    @EJB
    private CompanyProfileServiceLocal profiles;

    @GET
    public Response get(@Context HttpServletRequest request) {
        return call(request, actor -> Response.ok(profiles.get(actor)).build());
    }

    @PUT
    public Response update(CompanyProfileData data, @Context HttpServletRequest request) {
        return call(request, actor -> Response.ok(profiles.update(actor, data)).build());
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
