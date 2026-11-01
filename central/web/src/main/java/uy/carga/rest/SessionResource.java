package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.HashMap;
import java.util.Map;
import uy.carga.business.AuthServiceLocal;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.UserRole;
import uy.carga.mock.SessionUser;

/**
 * Sesión y vínculo de empresa en JSON. {@code AuthFilter} deja pública toda {@code /api}.
 * El servlet {@code /profile/company} sigue sirviendo el JSP.
 */
@Path("/")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class SessionResource {

    @EJB
    private AuthServiceLocal auth;

    @GET
    @Path("session")
    public Response session(@Context HttpServletRequest request) {
        SessionUser user = user(request);
        if (user == null) {
            return error(401, "Sesion requerida.");
        }
        return Response.ok(body(user)).build();
    }

    @GET
    @Path("companies")
    public Response companies(@Context HttpServletRequest request) {
        if (user(request) == null) {
            return error(401, "Sesion requerida.");
        }
        return Response.ok(auth.listCompanies()).build();
    }

    @POST
    @Path("profile/company")
    public Response link(LinkRequest body, @Context HttpServletRequest request) {
        SessionUser user = user(request);
        if (user == null) {
            return error(401, "Sesion requerida.");
        }
        if (body == null || body.companyId == null) {
            return error(400, "La empresa no existe.");
        }
        UserRole role;
        try {
            role = body.role == null ? null : UserRole.valueOf(body.role);
        } catch (IllegalArgumentException ex) {
            return error(400, "Tenés que indicar un rol.");
        }
        try {
            CitizenProfile profile = auth.linkCompany(user.getProfileId(), body.companyId, role);
            SessionUser updated = SessionUser.from(profile);
            request.getSession(false).setAttribute(SessionUser.SESSION_KEY, updated);
            return Response.ok(body(updated)).build();
        } catch (BusinessException ex) {
            return error(400, ex.getMessage());
        }
    }

    private SessionBody body(SessionUser user) {
        SessionBody body = new SessionBody();
        body.usuarioId = user.getUid();
        body.rol = user.getRole();
        body.empresaId = user.getCompanyId();
        body.nombre = user.getName();
        body.cedula = user.getNationalId();
        // El uid de AUTHORITY y ADMIN es un username, no un uid de gub.uy.
        if (esBackoffice(user)) {
            body.aviso = null;
            return body;
        }
        CitizenProfile profile = auth.findByUid(user.getUid());
        body.aviso = profile == null ? null : profile.getPdiNotice();
        return body;
    }

    private static boolean esBackoffice(SessionUser user) {
        String role = user.getRole();
        return UserRole.AUTHORITY.name().equals(role) || UserRole.ADMIN.name().equals(role);
    }

    private static SessionUser user(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(SessionUser.SESSION_KEY);
        return value instanceof SessionUser user ? user : null;
    }

    private static Response error(int status, String message) {
        Map<String, String> body = new HashMap<>();
        body.put("error", message);
        return Response.status(status).entity(body).build();
    }

    public static class SessionBody {
        public String usuarioId;
        public String rol;
        public Long empresaId;
        public String nombre;
        public String cedula;
        public String aviso;
    }

    public static class LinkRequest {
        public Long companyId;
        public String role;
    }
}
