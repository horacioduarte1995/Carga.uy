package uy.carga.web;

import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import uy.carga.business.Actor;
import uy.carga.business.InspectionServiceLocal;
import uy.carga.domain.InspectionException;
import uy.carga.mock.SessionUser;
import uy.carga.rest.InspectionIdentity;
import uy.carga.rest.InspectionRestResource;

@WebServlet("/official/cases")
public class OfficialCasesServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @EJB
    private InspectionServiceLocal inspection;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String id = req.getParameter("id");
        if (id == null || id.isBlank()) {
            list(req, resp);
            return;
        }
        detail(req, resp, id, null);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String id = req.getParameter("id");
        try {
            Long caseId = parseId(id);
            inspection.resolveCase(
                    actor(req),
                    caseId,
                    InspectionRestResource.decision(req.getParameter("decision")),
                    req.getParameter("fundamento"),
                    requiredLong(req.getParameter("version"), "La versión es obligatoria."));
            resp.sendRedirect(req.getContextPath() + "/official/cases?id=" + caseId + "&sent=1");
        } catch (InspectionException ex) {
            detail(req, resp, id, ex.getMessage());
        }
    }

    private void list(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            req.setAttribute("cases", inspection.getInbox(actor(req), null).getCases());
        } catch (InspectionException ex) {
            req.setAttribute("error", ex.getMessage());
        }
        req.getRequestDispatcher("/WEB-INF/jsp/official-cases.jsp").forward(req, resp);
    }

    private void detail(HttpServletRequest req, HttpServletResponse resp, String id, String error)
            throws ServletException, IOException {
        if (error != null) {
            req.setAttribute("error", error);
        }
        try {
            req.setAttribute("detail", inspection.getCase(actor(req), parseId(id)));
        } catch (InspectionException ex) {
            req.setAttribute("error", ex.getMessage());
        }
        req.getRequestDispatcher("/WEB-INF/jsp/official-case.jsp").forward(req, resp);
    }

    private static Actor actor(HttpServletRequest req) throws InspectionException {
        SessionUser user = (SessionUser) req.getSession().getAttribute(SessionUser.SESSION_KEY);
        Actor actor = InspectionIdentity.from(user);
        if (actor == null) {
            throw InspectionException.unauthenticated();
        }
        return actor;
    }

    private static Long parseId(String value) throws InspectionException {
        return requiredLong(value, "El identificador del caso no es válido.");
    }

    private static Long requiredLong(String value, String message) throws InspectionException {
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ex) {
            throw InspectionException.invalidData(message);
        }
    }
}
