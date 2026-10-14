package uy.carga.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import uy.carga.mock.UsuarioSesion;
import uy.carga.web.oidc.GubuyConfig;

@WebServlet("/logout")
public class LogoutServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        String idToken = session == null ? null : (String) session.getAttribute(SesionWeb.ID_TOKEN);
        boolean habiaSesion = session != null && (session.getAttribute(UsuarioSesion.SESSION_KEY) != null || idToken != null);
        if (session != null) {
            session.invalidate();
        }
        if (habiaSesion && idToken != null) {
            String destino = GubuyConfig.logoutEndpoint()
                    + "?id_token_hint=" + enc(idToken)
                    + "&post_logout_redirect_uri=" + enc(GubuyConfig.logoutRedirectUri());
            resp.sendRedirect(destino);
            return;
        }
        req.getRequestDispatcher("/WEB-INF/jsp/sesion-cerrada.jsp").forward(req, resp);
    }

    private static String enc(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
