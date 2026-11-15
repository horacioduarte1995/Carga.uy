package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import uy.carga.business.Actor;
import uy.carga.business.TripMonitorServiceLocal;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.mock.SessionUser;

/**
 * Pesajes guardados en el central, para el funcionario. La sesión la mira el recurso;
 * el rol, el servicio.
 */
@Path("/official/weighings")
@Produces(MediaType.APPLICATION_JSON)
public class OfficialWeighingRestResource {

    @EJB
    private TripMonitorServiceLocal trips;

    @GET
    public Response list(@QueryParam("desde") String desde, @QueryParam("hasta") String hasta,
                         @QueryParam("matricula") String matricula,
                         @QueryParam("pagina") @DefaultValue("1") String pagina,
                         @QueryParam("tamano") @DefaultValue("20") String tamano,
                         @Context HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        SessionUser user = session == null ? null : (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        Actor actor = InspectionIdentity.from(user);
        if (actor == null) {
            return error(Response.Status.UNAUTHORIZED, InspectionErrorCode.NO_AUTENTICADO.name(), "Sesion requerida.");
        }
        try {
            return Response.ok(trips.weighings(actor, desde, hasta, matricula, pagina, tamano)).build();
        } catch (AccessDeniedException e) {
            return error(Response.Status.FORBIDDEN, InspectionErrorCode.NO_AUTORIZADO.name(), e.getMessage());
        } catch (BusinessException e) {
            return error(Response.Status.BAD_REQUEST, InspectionErrorCode.DATO_INVALIDO.name(), e.getMessage());
        }
    }

    private static Response error(Response.Status status, String codigo, String mensaje) {
        InspectionError body = new InspectionError();
        body.setCodigo(codigo);
        body.setMensaje(mensaje);
        return Response.status(status).type(MediaType.APPLICATION_JSON).entity(body).build();
    }
}
