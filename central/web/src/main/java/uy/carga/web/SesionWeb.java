package uy.carga.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import uy.carga.mock.UsuarioSesion;

/**
 * Arma la sesion despues de un login valido y rota el id para no reutilizar la anterior.
 */
public final class SesionWeb {

    public static final String ID_TOKEN = "gubuy.idToken";
    public static final String STATE = "gubuy.state";
    public static final String TOKEN_SESION = "tokenSesion";
    public static final String TOKEN_EXPIRA = "tokenSesionExpira";

    private SesionWeb() {
    }

    public static void iniciar(HttpServletRequest request, UsuarioSesion usuario, String idToken) {
        HttpSession session = request.getSession(true);
        session.removeAttribute(STATE);
        request.changeSessionId();
        session = request.getSession(false);
        session.setAttribute(UsuarioSesion.SESSION_KEY, usuario);
        session.setAttribute(ID_TOKEN, idToken);
        session.setAttribute(TOKEN_SESION, UUID.randomUUID().toString());
        session.setAttribute(TOKEN_EXPIRA, Instant.now().plus(8, ChronoUnit.HOURS).toString());
    }
}
