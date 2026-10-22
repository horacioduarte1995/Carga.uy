package uy.carga.web;

import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import uy.carga.business.AuthServiceLocal;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.UserRole;
import uy.carga.mock.SessionUser;

@WebServlet("/profile/company")
public class LinkCompanyServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @EJB
    private AuthServiceLocal auth;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser user = user(req);
        if (user.getCompanyId() != null && user.getRole() != null) {
            resp.sendRedirect(req.getContextPath() + user.getHome());
            return;
        }
        req.setAttribute("companies", auth.listCompanies());
        req.getRequestDispatcher("/WEB-INF/jsp/link-company.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        SessionUser user = user(req);
        try {
            Long companyId = Long.valueOf(req.getParameter("companyId"));
            UserRole role = UserRole.valueOf(req.getParameter("role"));
            CitizenProfile profile = auth.linkCompany(user.getProfileId(), companyId, role);
            SessionUser updated = SessionUser.from(profile);
            req.getSession().setAttribute(SessionUser.SESSION_KEY, updated);
            resp.sendRedirect(req.getContextPath() + updated.getHome());
        } catch (BusinessException | IllegalArgumentException ex) {
            req.setAttribute("error", ex.getMessage());
            req.setAttribute("companies", auth.listCompanies());
            req.getRequestDispatcher("/WEB-INF/jsp/link-company.jsp").forward(req, resp);
        }
    }

    private static SessionUser user(HttpServletRequest req) {
        return (SessionUser) req.getSession().getAttribute(SessionUser.SESSION_KEY);
    }
}
