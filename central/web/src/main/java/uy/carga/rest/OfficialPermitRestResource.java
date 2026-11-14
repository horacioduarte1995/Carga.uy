package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import uy.carga.business.Actor;
import uy.carga.business.CompanyServiceLocal;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.mock.SessionUser;

/**
 * Fiscalización de permisos y vehículos para el frontoffice de funcionarios (RF-08): cuántos
 * vehículos tienen el PNC o la ITV vencidos, sin fecha o por vencer, en total y por empresa.
 * q busca por nombre, Nro. de empresa, RUT o matrícula; page empieza en 0 y trae 20 empresas.
 * La sesión la mira el recurso porque AuthFilter deja pública toda /api; el rol, el servicio.
 */
@Path("/official/permits")
@Produces(MediaType.APPLICATION_JSON)
public class OfficialPermitRestResource {

    @EJB
    private CompanyServiceLocal companies;

    @GET
    public Response overview(@QueryParam("q") String search, @QueryParam("page") String page,
                             @Context HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        SessionUser user = session == null ? null : (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        Actor actor = InspectionIdentity.from(user);
        if (actor == null) {
            return error(Response.Status.UNAUTHORIZED, InspectionErrorCode.NO_AUTENTICADO.name(), "Sesion requerida.");
        }
        Integer pageNumber = page(page);
        if (pageNumber == null) {
            return error(Response.Status.BAD_REQUEST, InspectionErrorCode.DATO_INVALIDO.name(),
                    "La página tiene que ser un número desde 0.");
        }
        try {
            return Response.ok(companies.permitOverview(actor, search, pageNumber)).build();
        } catch (AccessDeniedException e) {
            return error(Response.Status.FORBIDDEN, InspectionErrorCode.NO_AUTORIZADO.name(), e.getMessage());
        }
    }

    // Sin página es la primera; con texto o negativa, null
    private static Integer page(String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            int number = Integer.parseInt(value.trim());
            return number < 0 ? null : number;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Response error(Response.Status status, String codigo, String mensaje) {
        InspectionError body = new InspectionError();
        body.setCodigo(codigo);
        body.setMensaje(mensaje);
        return Response.status(status).type(MediaType.APPLICATION_JSON).entity(body).build();
    }
}
