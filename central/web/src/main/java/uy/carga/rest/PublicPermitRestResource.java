package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import uy.carga.business.CompanyServiceLocal;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.InspectionErrorCode;

/**
 * Validación pública de permisos (letra, Funcionalidades Ciudadanos - Frontoffice público, 2).
 * No pide sesión: AuthFilter ya deja pública toda /api.
 */
@Path("/public/permits")
@Produces(MediaType.APPLICATION_JSON)
public class PublicPermitRestResource {

    @EJB
    private CompanyServiceLocal companies;

    @GET
    public Response lookup(@QueryParam("q") String query) {
        try {
            return Response.ok(companies.publicPermit(query)).build();
        } catch (BusinessException e) {
            boolean missing = e.getMessage().startsWith("No hay una empresa");
            Response.Status status = missing ? Response.Status.NOT_FOUND : Response.Status.BAD_REQUEST;
            return error(status, InspectionErrorCode.DATO_INVALIDO.name(), e.getMessage());
        }
    }

    private static Response error(Response.Status status, String codigo, String mensaje) {
        InspectionError body = new InspectionError();
        body.setCodigo(codigo);
        body.setMensaje(mensaje);
        return Response.status(status).type(MediaType.APPLICATION_JSON).entity(body).build();
    }
}
