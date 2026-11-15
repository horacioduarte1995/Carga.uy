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
import uy.carga.mock.SessionUser;
import uy.carga.web.oidc.GubuyConfig;

@WebServlet("/logout")
public class LogoutServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        String idToken = session == null ? null : (String) session.getAttribute(WebSession.ID_TOKEN);
        boolean hadSession = session != null && (session.getAttribute(SessionUser.SESSION_KEY) != null || idToken != null);
        if (session != null) {
            session.invalidate();
        }
        if (hadSession && idToken != null) {
            String destination = GubuyConfig.logoutEndpoint()
                    + "?client_id=" + enc(GubuyConfig.clientId())
                    + "&id_token_hint=" + enc(idToken)
                    + "&post_logout_redirect_uri=" + enc(GubuyConfig.logoutRedirectUri());
            resp.sendRedirect(destination);
            return;
        }
        req.getRequestDispatcher("/WEB-INF/jsp/logged-out.jsp").forward(req, resp);
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
