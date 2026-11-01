package uy.carga.web;

import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import uy.carga.business.Actor;
import uy.carga.business.BackofficeUserServiceLocal;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.domain.UserRole;
import uy.carga.mock.SessionUser;

@WebServlet("/backoffice")
public class BackofficeHomeServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @EJB
    private BackofficeUserServiceLocal users;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser user = BackofficeAuthFilter.usuario(req);
        if (user == null || !BackofficeAuthFilter.esRolDeBackoffice(user)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (UserRole.ADMIN.name().equals(user.getRole())) {
            Actor actor = BackofficeAuthFilter.actor(req);
            try {
                req.setAttribute("usuarios", users.listar(actor));
            } catch (AccessDeniedException ex) {
                resp.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            HttpSession session = req.getSession(false);
            if (session != null) {
                Object error = session.getAttribute(BackofficeUsersServlet.ERROR);
                session.removeAttribute(BackofficeUsersServlet.ERROR);
                req.setAttribute("error", error);
            }
            req.getRequestDispatcher("/WEB-INF/jsp/backoffice-admin.jsp").forward(req, resp);
            return;
        }
        req.getRequestDispatcher("/WEB-INF/jsp/backoffice-authority.jsp").forward(req, resp);
    }
}
