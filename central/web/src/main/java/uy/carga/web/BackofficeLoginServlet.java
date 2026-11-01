package uy.carga.web;

import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import uy.carga.business.BackofficeAuthServiceLocal;
import uy.carga.business.exception.UnauthorizedException;
import uy.carga.mock.SessionUser;

@WebServlet("/backoffice/login")
public class BackofficeLoginServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @EJB
    private BackofficeAuthServiceLocal auth;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (BackofficeAuthFilter.esRolDeBackoffice(BackofficeAuthFilter.usuario(req))) {
            resp.sendRedirect(req.getContextPath() + "/backoffice");
            return;
        }
        req.getRequestDispatcher("/WEB-INF/jsp/backoffice-login.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        try {
            SessionUser user = auth.autenticar(req.getParameter("username"), req.getParameter("password"));
            WebSession.start(req, user, null);
            resp.sendRedirect(req.getContextPath() + "/backoffice");
        } catch (UnauthorizedException ex) {
            req.setAttribute("error", ex.getMessage());
            req.getRequestDispatcher("/WEB-INF/jsp/backoffice-login.jsp").forward(req, resp);
        }
    }
}
