package uy.carga.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import uy.carga.mock.SessionUser;
import uy.carga.web.oidc.GubuyConfig;

@WebServlet("/login")
public class LoginServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        SessionUser user = session == null
                ? null
                : (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        if (user != null) {
            resp.sendRedirect(req.getContextPath() + user.getHome());
            return;
        }
        if (!GubuyConfig.secretConfigured()) {
            req.setAttribute("error", "Falta KEYCLOAK_CLIENT_SECRET en el entorno del servidor.");
        }
        req.getRequestDispatcher("/WEB-INF/jsp/login.jsp").forward(req, resp);
    }
}
