package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.HashMap;
import java.util.Map;
import uy.carga.business.AuthServiceBean;
import uy.carga.business.AuthServiceLocal;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.UserRole;
import uy.carga.mock.SessionUser;

/**
 * Sesión en JSON. {@code AuthFilter} deja pública toda {@code /api}.
 * La empresa y el rol ya no los elige cada uno: los asignan el funcionario y el administrador por
 * cédula (RF-07).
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
        body.aviso = visibleNotice(profile == null ? null : profile.getPdiNotice());
        return body;
    }

    /** El aviso de la DNIC no se muestra. El de menor de edad sí, si llegara a haber sesión. */
    private static String visibleNotice(String notice) {
        return AuthServiceBean.MINOR.equals(notice) ? notice : null;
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

}
