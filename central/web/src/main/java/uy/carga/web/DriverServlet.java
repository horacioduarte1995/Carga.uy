package uy.carga.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

@WebServlet("/driver")
public class DriverServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("sessionToken", req.getSession().getAttribute(WebSession.SESSION_TOKEN));
        req.setAttribute("tokenExpires", req.getSession().getAttribute(WebSession.SESSION_TOKEN_EXPIRES));
        req.getRequestDispatcher("/WEB-INF/jsp/driver.jsp").forward(req, resp);
    }
}
