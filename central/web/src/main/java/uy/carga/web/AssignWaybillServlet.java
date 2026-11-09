package uy.carga.web;

import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import uy.carga.business.Actor;
import uy.carga.business.WaybillServiceLocal;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.Waybill;
import uy.carga.mock.SessionUser;
import uy.carga.rest.InspectionIdentity;

@WebServlet("/waybills/assign")
public class AssignWaybillServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @EJB
    private WaybillServiceLocal waybillService;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser user = (SessionUser) req.getSession().getAttribute(SessionUser.SESSION_KEY);
        Actor actor = InspectionIdentity.from(user);
        try {
            Long waybillId = Long.valueOf(req.getParameter("id"));
            Waybill waybill = waybillService.get(actor, waybillId);
            req.setAttribute("user", user);
            req.setAttribute("waybill", waybill);
            req.setAttribute("vehicles", waybillService.listAuthorizedVehicles(actor, waybillId));
            req.setAttribute("drivers", waybillService.listDrivers(actor));
            req.getRequestDispatcher("/WEB-INF/jsp/assign-waybill.jsp").forward(req, resp);
        } catch (AccessDeniedException | BusinessException | NumberFormatException ex) {
            resp.sendRedirect(req.getContextPath() + "/waybills?error=" + encode(ex.getMessage()));
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser user = (SessionUser) req.getSession().getAttribute(SessionUser.SESSION_KEY);
        try {
            Long waybillId = Long.valueOf(req.getParameter("waybillId"));
            Long vehicleId = Long.valueOf(req.getParameter("vehicleId"));
            Long driverId = Long.valueOf(req.getParameter("driverId"));
            waybillService.assignVehicleAndDriver(InspectionIdentity.from(user), waybillId, vehicleId, driverId);
            resp.sendRedirect(req.getContextPath() + "/waybills?assigned=" + waybillId);
        } catch (AccessDeniedException | BusinessException | NumberFormatException ex) {
            req.setAttribute("error", ex.getMessage());
            doGet(req, resp);
        }
    }

    private String encode(String msg) {
        return msg == null ? "" : msg.replace(' ', '+');
    }
}
