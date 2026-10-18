package uy.carga.web;

import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import uy.carga.business.WaybillServiceLocal;
import uy.carga.mock.SessionUser;

@WebServlet("/waybills")
public class ListWaybillsServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @EJB
    private WaybillServiceLocal waybillService;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser user = (SessionUser) req.getSession().getAttribute(SessionUser.SESSION_KEY);
        req.setAttribute("user", user);
        req.setAttribute("waybills", waybillService.listByCompany(user.getCompanyId()));
        req.getRequestDispatcher("/WEB-INF/jsp/list-waybills.jsp").forward(req, resp);
    }
}
