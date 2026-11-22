package uy.carga.web;

import jakarta.ejb.EJB;
import jakarta.json.Json;
import jakarta.json.JsonObjectBuilder;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Instant;
import uy.carga.business.DriverAccessServiceLocal;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.mock.SessionUser;
import uy.carga.mock.TestLoginLocal;

/**
 * Login de desarrollo, reemplazable por gub.uy. No es OIDC.
 * {@code GET} o {@code POST /dev/login?perfil=funcionario|ciudadano-a|ciudadano-b|chofer}.
 */
@WebServlet("/dev/login")
public class TestLoginServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @EJB
    private TestLoginLocal testLogin;

    @EJB
    private DriverAccessServiceLocal driverAccess;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!devLoginEnabled()) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        signIn(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!devLoginEnabled()) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        signIn(req, resp);
    }

    /** Cerrado si la variable falta o no vale exactamente {@code true}. */
    boolean devLoginEnabled() {
        return "true".equals(environment("DEV_LOGIN_ENABLED"));
    }

    String environment(String name) {
        return System.getenv(name);
    }

    private void signIn(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            SessionUser usuario = testLogin.signIn(req.getParameter("perfil"));
            WebSession.start(req, usuario, null);
            HttpSession session = req.getSession(false);
            String sessionToken = (String) session.getAttribute(WebSession.SESSION_TOKEN);
            if ("DRIVER".equals(usuario.getRole()) && usuario.getNationalId() != null) {
                String expires = (String) session.getAttribute(WebSession.SESSION_TOKEN_EXPIRES);
                driverAccess.issue(sessionToken, usuario.getNationalId(), Instant.parse(expires));
            }
            resp.setStatus(HttpServletResponse.SC_OK);
            resp.setContentType("application/json");
            resp.setCharacterEncoding("UTF-8");
            JsonObjectBuilder cuerpo = Json.createObjectBuilder()
                    .add("usuarioId", usuario.getUid())
                    .add("rol", usuario.getRole());
            if ("DRIVER".equals(usuario.getRole())) {
                cuerpo.add("token", sessionToken);
            }
            if (usuario.getName() != null && !usuario.getName().isBlank()) {
                cuerpo.add("nombre", usuario.getName());
            }
            if (usuario.getCompanyId() == null) {
                cuerpo.addNull("empresaId");
            } else {
                cuerpo.add("empresaId", usuario.getCompanyId());
            }
            resp.getWriter().write(cuerpo.build().toString());
        } catch (BusinessException ex) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            resp.setContentType("application/json");
            resp.setCharacterEncoding("UTF-8");
            resp.getWriter().write(Json.createObjectBuilder()
                    .add("codigo", InspectionErrorCode.DATO_INVALIDO.name())
                    .add("mensaje", ex.getMessage())
                    .build()
                    .toString());
        }
    }
}
