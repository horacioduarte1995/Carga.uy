package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonObjectBuilder;
import jakarta.json.JsonValue;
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
import uy.carga.business.BackofficeAuthServiceLocal;
import uy.carga.business.BackofficeUserServiceLocal;
import uy.carga.business.InspectionParameterServiceLocal;
import uy.carga.business.PeripheralNodeServiceLocal;
import uy.carga.business.UserAssignmentServiceLocal;
import uy.carga.business.dto.BackofficeUserView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.business.exception.UnauthorizedException;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.domain.UserRole;
import uy.carga.mock.SessionUser;
import uy.carga.web.WebSession;

/**
 * Login y ABM de usuarios del backoffice, funcionarios (RF-07) y parámetros de fiscalización (RF-14).
 * La sesión la mira el recurso porque {@code AuthFilter} deja pública toda {@code /api}.
 * El Actor sale de la sesión; el rol del body es el del usuario que se está editando.
 */
@Path("/backoffice")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class BackofficeRestResource {

    @EJB
    private BackofficeAuthServiceLocal auth;

    @EJB
    private BackofficeUserServiceLocal users;

    @EJB
    private InspectionParameterServiceLocal parameters;

    @EJB
    private UserAssignmentServiceLocal assignments;

    @EJB
    private PeripheralNodeServiceLocal nodes;

    @POST
    @Path("/login")
    public Response login(LoginRequest body, @Context HttpServletRequest request) {
        try {
            SessionUser user = auth.autenticar(body == null ? null : body.username, body == null ? null : body.password);
            WebSession.start(request, user, null);
            return Response.ok(loginBody(user)).build();
        } catch (UnauthorizedException e) {
            return error(Response.Status.UNAUTHORIZED, InspectionErrorCode.NO_AUTENTICADO.name(), "Credenciales inválidas");
        }
    }

    @GET
    @Path("/users")
    public Response list(@Context HttpServletRequest request) {
        return call(request, actor -> Response.ok(users.listar(actor)).build());
    }

    @POST
    @Path("/users")
    public Response create(UserCreate body, @Context HttpServletRequest request) {
        return call(request, actor -> {
            if (body == null) {
                throw new BusinessException("Faltan los datos del usuario.");
            }
            BackofficeUserView created = users.crear(actor, body.username, body.fullName, body.password, rol(body.role));
            return Response.status(Response.Status.CREATED).entity(created).build();
        });
    }

    @PUT
    @Path("/users/{id}")
    public Response rename(@PathParam("id") Long id, NameRequest body, @Context HttpServletRequest request) {
        return call(request, actor -> {
            if (body == null) {
                throw new BusinessException("Faltan los datos del usuario.");
            }
            return Response.ok(users.modificar(actor, id, body.fullName)).build();
        });
    }

    @PUT
    @Path("/users/{id}/role")
    public Response role(@PathParam("id") Long id, RoleRequest body, @Context HttpServletRequest request) {
        return call(request, actor -> {
            if (body == null) {
                throw new BusinessException("Tenés que indicar un rol.");
            }
            return Response.ok(users.cambiarRol(actor, id, rol(body.role))).build();
        });
    }

    @PUT
    @Path("/users/{id}/active")
    public Response active(@PathParam("id") Long id, ActiveRequest body, @Context HttpServletRequest request) {
        return call(request, actor -> {
            if (body == null) {
                throw new BusinessException("Faltan los datos del usuario.");
            }
            return Response.ok(users.activar(actor, id, body.active)).build();
        });
    }

    @PUT
    @Path("/users/{id}/password")
    public Response password(@PathParam("id") Long id, PasswordRequest body, @Context HttpServletRequest request) {
        return call(request, actor -> {
            users.restablecerContrasena(actor, id, body == null ? null : body.password);
            return Response.noContent().build();
        });
    }

    // Parámetros de fiscalización (RF-14): plazo de descargo y tolerancias del CUC-02
    @GET
    @Path("/inspection-parameters")
    public Response parameters(@Context HttpServletRequest request) {
        return call(request, actor -> Response.ok(parameters.get(actor)).build());
    }

    @PUT
    @Path("/inspection-parameters")
    public Response updateParameters(ParametersRequest body, @Context HttpServletRequest request) {
        return call(request, actor -> {
            if (body == null) {
                throw new BusinessException("Faltan los parámetros.");
            }
            return Response.ok(parameters.update(actor, body.defenseDeadlineDays, body.excessWeightTolerancePercent,
                    body.routeDeviationToleranceMeters)).build();
        });
    }

    @GET
    @Path("/peripheral-nodes")
    public Response listNodes(@Context HttpServletRequest request) {
        return call(request, actor -> Response.ok(nodes.list(actor)).build());
    }

    @POST
    @Path("/peripheral-nodes")
    public Response createNode(NodeRequest body, @Context HttpServletRequest request) {
        return call(request, actor -> {
            if (body == null) {
                throw new BusinessException("Faltan los datos del nodo.");
            }
            return Response.status(Response.Status.CREATED)
                    .entity(nodes.create(actor, body.kind, body.name, body.baseUrl, body.apiKey, body.enabled))
                    .build();
        });
    }

    @PUT
    @Path("/peripheral-nodes/{id}")
    public Response updateNode(@PathParam("id") Long id, NodeRequest body, @Context HttpServletRequest request) {
        return call(request, actor -> {
            if (body == null) {
                throw new BusinessException("Faltan los datos del nodo.");
            }
            return Response.ok(nodes.update(actor, id, body.name, body.baseUrl, body.apiKey, body.enabled)).build();
        });
    }

    @DELETE
    @Path("/peripheral-nodes/{id}")
    public Response deleteNode(@PathParam("id") Long id, @Context HttpServletRequest request) {
        return call(request, actor -> {
            nodes.delete(actor, id);
            return Response.noContent().build();
        });
    }

    // Funcionarios (RF-07): el administrador da el rol por cédula, antes o después de que entre
    @GET
    @Path("/directory")
    public Response directory(@Context HttpServletRequest request) {
        return call(request, actor -> Response.ok(assignments.listDirectory(actor)).build());
    }

    @GET
    @Path("/officials")
    public Response officials(@Context HttpServletRequest request) {
        return call(request, actor -> Response.ok(assignments.listOfficials(actor)).build());
    }

    @POST
    @Path("/officials")
    public Response assignOfficial(OfficialRequest body, @Context HttpServletRequest request) {
        return call(request, actor -> {
            if (body == null) {
                throw new BusinessException("Faltan los datos del funcionario.");
            }
            return Response.status(Response.Status.CREATED)
                    .entity(assignments.assignOfficial(actor, body.nationalId, body.name))
                    .build();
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
            return error(Response.Status.BAD_REQUEST, InspectionErrorCode.DATO_INVALIDO.name(), e.getMessage());
        }
    }

    private static Actor actor(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        SessionUser user = session == null ? null : (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        return InspectionIdentity.from(user);
    }

    private static UserRole rol(String value) throws BusinessException {
        if (value == null || value.isBlank()) {
            throw new BusinessException("Tenés que indicar un rol.");
        }
        try {
            return UserRole.valueOf(value.trim());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("El rol tiene que ser AUTHORITY o ADMIN.");
        }
    }

    private static JsonObject loginBody(SessionUser user) {
        JsonObjectBuilder body = Json.createObjectBuilder()
                .add("usuarioId", user.getUid())
                .add("rol", user.getRole());
        if (user.getName() == null) {
            body.add("nombre", JsonValue.NULL);
        } else {
            body.add("nombre", user.getName());
        }
        return body.add("empresaId", JsonValue.NULL).build();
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

    public static class LoginRequest {
        public String username;
        public String password;
    }

    public static class UserCreate {
        public String username;
        public String fullName;
        public String password;
        public String role;
    }

    public static class NameRequest {
        public String fullName;
    }

    public static class RoleRequest {
        public String role;
    }

    public static class ActiveRequest {
        public boolean active;
    }

    public static class OfficialRequest {
        public String nationalId;
        public String name;
    }

    public static class ParametersRequest {
        public Integer defenseDeadlineDays;
        public Double excessWeightTolerancePercent;
        public Double routeDeviationToleranceMeters;
    }

    public static class PasswordRequest {
        public String password;
    }

    public static class NodeRequest {
        public String kind;
        public String name;
        public String baseUrl;
        public String apiKey;
        public boolean enabled;
    }
}
