package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import uy.carga.business.Actor;
import uy.carga.business.CompanyServiceLocal;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.mock.SessionUser;

/**
 * Fiscalización de permisos y vehículos para el frontoffice de funcionarios (RF-08): los
 * vehículos de todas las empresas con el estado de su PNC y su ITV.
 * La sesión la mira el recurso porque AuthFilter deja pública toda /api; el rol, el servicio.
 */
@Path("/official/vehicles")
@Produces(MediaType.APPLICATION_JSON)
public class OfficialVehicleRestResource {

    @EJB
    private CompanyServiceLocal companies;

    @GET
    public Response list(@Context HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        SessionUser user = session == null ? null : (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        Actor actor = InspectionIdentity.from(user);
        if (actor == null) {
            return error(Response.Status.UNAUTHORIZED, InspectionErrorCode.NO_AUTENTICADO.name(), "Sesion requerida.");
        }
        try {
            return Response.ok(companies.vehiclePermits(actor)).build();
        } catch (AccessDeniedException e) {
            return error(Response.Status.FORBIDDEN, InspectionErrorCode.NO_AUTORIZADO.name(), e.getMessage());
        }
    }

    private static Response error(Response.Status status, String codigo, String mensaje) {
        InspectionError body = new InspectionError();
        body.setCodigo(codigo);
        body.setMensaje(mensaje);
        return Response.status(status).type(MediaType.APPLICATION_JSON).entity(body).build();
    }
}
