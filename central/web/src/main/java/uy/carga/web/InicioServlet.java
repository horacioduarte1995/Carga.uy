package uy.carga.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import uy.carga.mock.UsuarioSesion;
import uy.carga.web.oidc.GubuyConfig;

@WebServlet("/login")
public class InicioServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        UsuarioSesion usuario = session == null
                ? null
                : (UsuarioSesion) session.getAttribute(UsuarioSesion.SESSION_KEY);
        if (usuario != null) {
            resp.sendRedirect(req.getContextPath() + usuario.getHome());
            return;
        }
        if (!GubuyConfig.secretoConfigurado()) {
            req.setAttribute("error", "Falta GUBUY_CLIENT_SECRET en el entorno del servidor.");
        }
        req.getRequestDispatcher("/WEB-INF/jsp/login.jsp").forward(req, resp);
    }
}
