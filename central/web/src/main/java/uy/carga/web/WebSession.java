package uy.carga.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import uy.carga.mock.SessionUser;

/**
 * Arma la sesion despues de un login valido y rota el id para no reutilizar la anterior.
 */
public final class WebSession {

    public static final String ID_TOKEN = "gubuy.idToken";
    public static final String STATE = "gubuy.state";
    public static final String SESSION_TOKEN = "sessionToken";
    public static final String SESSION_TOKEN_EXPIRES = "sessionTokenExpires";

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
}
