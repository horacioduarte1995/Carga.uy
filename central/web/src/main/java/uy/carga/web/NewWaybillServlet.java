package uy.carga.web;

import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import uy.carga.business.WaybillServiceLocal;
import uy.carga.business.dto.CreateWaybillRequest;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.Waybill;
import uy.carga.mock.SessionUser;
import uy.carga.rest.InspectionIdentity;

@WebServlet("/waybills/new")
public class NewWaybillServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @EJB
    private WaybillServiceLocal waybillService;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        loadCatalogs(req);
        req.getRequestDispatcher("/WEB-INF/jsp/new-waybill.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser user = (SessionUser) req.getSession().getAttribute(SessionUser.SESSION_KEY);

        CreateWaybillRequest request = new CreateWaybillRequest();
        try {
            request.setIndustryId(parseLong(req.getParameter("industryId")));
            request.setCargoTypeId(parseLong(req.getParameter("cargoTypeId")));
            request.setVolume(kilograms(parseDecimal(req.getParameter("volume"))));
            request.setTripDate(parseDate(req.getParameter("tripDate")));
            request.setOrigin(req.getParameter("origin"));
            request.setDestination(req.getParameter("destination"));
            request.setOriginAddress(req.getParameter("originAddress"));
            request.setDestinationAddress(req.getParameter("destinationAddress"));

            Waybill waybill = waybillService.createWaybill(InspectionIdentity.from(user), user.getName(), request);

            String action = req.getParameter("action");
            if ("assign".equals(action)) {
                resp.sendRedirect(req.getContextPath() + "/waybills/assign?id=" + waybill.getId());
            } else {
                resp.sendRedirect(req.getContextPath() + "/waybills?created=" + waybill.getId());
            }
        } catch (AccessDeniedException | BusinessException | IllegalArgumentException ex) {
            if (request.getVolume() != null) {
                request.setVolume(request.getVolume().movePointLeft(3));
            }
            req.setAttribute("error", ex.getMessage());
            req.setAttribute("form", request);
            loadCatalogs(req);
            req.getRequestDispatcher("/WEB-INF/jsp/new-waybill.jsp").forward(req, resp);
        }
    }

    private void loadCatalogs(HttpServletRequest req) {
        SessionUser user = (SessionUser) req.getSession().getAttribute(SessionUser.SESSION_KEY);
        req.setAttribute("user", user);
        req.setAttribute("industries", waybillService.listIndustries());
        req.setAttribute("cargoTypes", waybillService.listCargoTypes());
    }

    private Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return Long.valueOf(value);
    }

    /** La pantalla pide toneladas. La Guía guarda kilos. */
    private static BigDecimal kilograms(BigDecimal tonnes) {
        return tonnes == null ? null : tonnes.movePointRight(3);
    }

    private BigDecimal parseDecimal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return new BigDecimal(value.replace(',', '.'));
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return LocalDate.parse(value);
    }
}
