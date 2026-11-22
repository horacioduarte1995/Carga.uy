package uy.carga.web;

import jakarta.ejb.EJB;
import jakarta.json.JsonObject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.logging.Level;
import java.util.logging.Logger;
import uy.carga.business.AuthServiceBean;
import uy.carga.business.AuthServiceLocal;
import uy.carga.business.DriverAccessServiceLocal;
import uy.carga.domain.CitizenProfile;
import uy.carga.mock.SessionUser;
import uy.carga.web.oidc.GubuyClient;
import uy.carga.web.oidc.GubuyConfig;
import uy.carga.web.oidc.GubuyException;
import uy.carga.web.oidc.GubuyIdentity;

@WebServlet("/login/callback")
public class GubuyCallbackServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOG = Logger.getLogger(GubuyCallbackServlet.class.getName());

    @EJB
    private AuthServiceLocal auth;

    @EJB
    private DriverAccessServiceLocal driverAccess;

    private final GubuyClient client = new GubuyClient();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String error = req.getParameter("error");
        if (error != null && !error.isBlank()) {
            auth.recordLoginEvent(null, "ERROR", error);
            redirectWithError(req, resp, "Keycloak rechazo el ingreso.");
            return;
        }

        HttpSession session = req.getSession(false);
        String expected = session == null ? null : (String) session.getAttribute(WebSession.STATE);
        String received = req.getParameter("state");
        if (expected == null || !expected.equals(received)) {
            auth.recordLoginEvent(null, "ERROR", "invalid state");
            redirectWithError(req, resp, "El state no coincide. Volve a iniciar sesion.");
            return;
        }

        String code = req.getParameter("code");
        if (code == null || code.isBlank()) {
            auth.recordLoginEvent(null, "ERROR", "missing code");
            redirectWithError(req, resp, "Keycloak no devolvio el codigo de autorizacion.");
            return;
        }

        try {
            String redirectUri = (String) session.getAttribute(WebSession.REDIRECT_URI);
            if (redirectUri == null || redirectUri.isBlank()) {
                redirectUri = GubuyConfig.redirectUri();
            }
            GubuyClient.Token token = client.exchangeCode(code, redirectUri);
            JsonObject claims = client.validateIdToken(token.idToken());
            JsonObject userinfo = null;
            try {
                userinfo = client.userinfo(token.accessToken());
            } catch (GubuyException ex) {
                LOG.warning("userinfo not available, using the id_token claims");
            }
            GubuyIdentity identity = GubuyIdentity.from(userinfo, claims);

            CitizenProfile profile = auth.findByUid(identity.getUid());
            if (profile == null) {
                profile = auth.relinkByNationalId(identity.getUid(), identity.getNationalId());
            }
            if (profile == null) {
                profile = auth.createProfile(identity.getUid(), identity.getName(), identity.getEmail(), identity.getNationalId());
            } else if (profile.isPdiPending()) {
                profile = auth.refreshPending(identity.getUid());
            }
            if (isMinor(profile)) {
                auth.recordLoginEvent(identity.getUid(), "RECHAZADO", "menor de edad");
                redirectWithError(req, resp, profile.getPdiNotice() == null ? AuthServiceBean.MINOR : profile.getPdiNotice());
                return;
            }
            auth.recordLoginEvent(identity.getUid(), "OK", "login");

            SessionUser user = SessionUser.from(profile);
            WebSession.start(req, user, token.idToken());
            HttpSession current = req.getSession(false);
            String sessionToken = (String) current.getAttribute(WebSession.SESSION_TOKEN);
            String expires = (String) current.getAttribute(WebSession.SESSION_TOKEN_EXPIRES);
            driverAccess.issue(sessionToken, user.getNationalId(), java.time.Instant.parse(expires));
            String mobileReturn = (String) current.getAttribute(WebSession.MOBILE_RETURN);
            current.removeAttribute(WebSession.MOBILE_RETURN);
            if (mobileReturn != null) {
                if (user.getNationalId() == null || user.getNationalId().isBlank()) {
                    resp.sendRedirect(WebSession.mobileRedirect(mobileReturn, "error", "Keycloak no devolvio la cedula."));
                    return;
                }
                String back = WebSession.mobileRedirect(mobileReturn, "token", sessionToken);
                if (user.getName() != null && !user.getName().isBlank()) {
                    back = WebSession.mobileRedirect(back, "nombre", user.getName());
                }
                resp.sendRedirect(back);
                return;
            }
            resp.sendRedirect(GubuyConfig.frontReturn(user.getHome()));
        } catch (GubuyException ex) {
            auth.recordLoginEvent(null, "ERROR", ex.getMessage());
            redirectWithError(req, resp, ex.getMessage());
        } catch (RuntimeException ex) {
            LOG.log(Level.SEVERE, "Could not complete the Keycloak login", ex);
            auth.recordLoginEvent(null, "ERROR", "internal error");
            redirectWithError(req, resp, "No se pudo completar el inicio de sesion.");
        }
    }

    private static boolean isMinor(CitizenProfile profile) {
        LocalDate birth = profile.getBirthDate();
        return birth != null && birth.plusYears(18).isAfter(LocalDate.now(ZoneId.of("America/Montevideo")));
    }

    private static void redirectWithError(HttpServletRequest req, HttpServletResponse resp, String message)
            throws IOException {
        HttpSession session = req.getSession(false);
        String mobileReturn = session == null ? null : (String) session.getAttribute(WebSession.MOBILE_RETURN);
        if (session != null) {
            session.removeAttribute(WebSession.MOBILE_RETURN);
        }
        if (mobileReturn != null) {
            resp.sendRedirect(WebSession.mobileRedirect(mobileReturn, "error", message));
            return;
        }
        resp.sendRedirect(GubuyConfig.frontError(message));
    }
}
