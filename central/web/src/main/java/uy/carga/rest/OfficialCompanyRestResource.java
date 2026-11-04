package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import uy.carga.business.Actor;
import uy.carga.business.CompanyServiceLocal;
import uy.carga.business.UserAssignmentServiceLocal;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.domain.UserRole;
import uy.carga.mock.SessionUser;

/**
 * Empresas transportistas para el frontoffice de funcionarios (RF-07): listado, alta, consulta y
 * asociación de usuarios por cédula.
 * La sesión la mira el recurso porque AuthFilter deja pública toda /api; el rol, el servicio.
 */
@Path("/official/companies")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class OfficialCompanyRestResource {

    @EJB
    private CompanyServiceLocal companies;

    @EJB
    private UserAssignmentServiceLocal assignments;

    @GET
    public Response list(@Context HttpServletRequest request) {
        return call(request, actor -> Response.ok(companies.list(actor)).build());
    }

    @POST
    public Response create(CompanyRequest body, @Context HttpServletRequest request) {
        return call(request, actor -> {
            if (body == null) {
                throw new BusinessException("Faltan los datos de la empresa.");
            }
            return Response.status(Response.Status.CREATED)
                    .entity(companies.create(actor, body.rut, body.name, body.publicName, body.registrationNumber,
                            body.address))
                    .build();
        });
    }

    @GET
    @Path("/{id}")
    public Response detail(@PathParam("id") Long id, @Context HttpServletRequest request) {
        return call(request, actor -> Response.ok(companies.detail(actor, id)).build());
    }

    // Asocia un ciudadano o un chofer por cédula. Si nunca entró con gub.uy, queda pendiente
    @POST
    @Path("/{id}/users")
    public Response assign(@PathParam("id") Long id, AssignmentRequest body, @Context HttpServletRequest request) {
        return call(request, actor -> {
            if (body == null) {
                throw new BusinessException("Faltan los datos del usuario.");
            }
            return Response.status(Response.Status.CREATED)
                    .entity(assignments.assignToCompany(actor, id, body.nationalId, body.name, role(body.role)))
                    .build();
        });
    }

    private static UserRole role(String value) throws BusinessException {
        if ("CITIZEN".equals(value)) {
            return UserRole.CITIZEN;
        }
        if ("DRIVER".equals(value)) {
            return UserRole.DRIVER;
        }
        throw new BusinessException("El rol tiene que ser ciudadano o chofer.");
    }

    private Response call(HttpServletRequest request, Call call) {
        HttpSession session = request.getSession(false);
        SessionUser user = session == null ? null : (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        Actor actor = InspectionIdentity.from(user);
        if (actor == null) {
            return error(Response.Status.UNAUTHORIZED, InspectionErrorCode.NO_AUTENTICADO.name(), "Sesion requerida.");
        }
        try {
            return call.run(actor);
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

    @FunctionalInterface
    private interface Call {
        Response run(Actor actor) throws AccessDeniedException, BusinessException;
    }

    public static class AssignmentRequest {
        public String nationalId;
        public String name;
        public String role;
    }

    public static class CompanyRequest {
        public String rut;
        public String name;
        public String publicName;
        public String registrationNumber;
        public String address;
    }
}
