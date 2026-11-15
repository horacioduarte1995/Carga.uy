package uy.carga.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import uy.carga.mock.SessionUser;

/**
 * Arma la sesion despues de un login valido y rota el id para no reutilizar la anterior.
 */
public final class WebSession {

    public static final String ID_TOKEN = "oidc.idToken";
    public static final String STATE = "oidc.state";
    public static final String REDIRECT_URI = "oidc.redirectUri";
    // gub.uy: public static final String ID_TOKEN = "gubuy.idToken";
    // gub.uy: public static final String STATE = "gubuy.state";
    public static final String SESSION_TOKEN = "sessionToken";
    public static final String SESSION_TOKEN_EXPIRES = "sessionTokenExpires";
    public static final String MOBILE_RETURN = "login.mobileReturn";

    private WebSession() {
    }

    public static void start(HttpServletRequest request, SessionUser user, String idToken) {
        HttpSession session = request.getSession(true);
        session.removeAttribute(STATE);
        request.changeSessionId();
        session = request.getSession(false);
        session.setAttribute(SessionUser.SESSION_KEY, user);
        session.setAttribute(ID_TOKEN, idToken);
        session.setAttribute(SESSION_TOKEN, UUID.randomUUID().toString());
        session.setAttribute(SESSION_TOKEN_EXPIRES, Instant.now().plus(8, ChronoUnit.HOURS).toString());
    }

    /**
     * Vuelta que la app del chofer puede abrir. No se acepta una dirección web,
     * para no redirigir el token a otro sitio.
     */
    public static String mobileReturn(String candidate) {
        if (candidate == null) {
            return null;
        }
        String value = candidate.trim();
        if (value.startsWith("carga://auth") || value.startsWith("exp://") || value.startsWith("exps://")) {
            return value;
        }
        return null;
    }

    public static String mobileRedirect(String returnUrl, String name, String value) {
        String separator = returnUrl.contains("?") ? "&" : "?";
        return returnUrl + separator + name + "=" + URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
