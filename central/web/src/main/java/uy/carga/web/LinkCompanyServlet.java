package uy.carga.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import uy.carga.mock.SessionUser;

/** Aviso para quien entró con gub.uy y todavía no tiene empresa: se la asigna un funcionario (RF-07). */
@WebServlet("/profile/company")
public class LinkCompanyServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser user = user(req);
        if (user.getCompanyId() != null && user.getRole() != null) {
            resp.sendRedirect(req.getContextPath() + user.getHome());
            return;
        }
        req.getRequestDispatcher("/WEB-INF/jsp/link-company.jsp").forward(req, resp);
    }

    private static SessionUser user(HttpServletRequest req) {
        return (SessionUser) req.getSession().getAttribute(SessionUser.SESSION_KEY);
    }
}
