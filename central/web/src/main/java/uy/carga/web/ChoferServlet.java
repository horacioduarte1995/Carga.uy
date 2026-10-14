package uy.carga.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

@WebServlet("/chofer")
public class ChoferServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("tokenSesion", req.getSession().getAttribute(SesionWeb.TOKEN_SESION));
        req.setAttribute("tokenExpira", req.getSession().getAttribute(SesionWeb.TOKEN_EXPIRA));
        req.getRequestDispatcher("/WEB-INF/jsp/chofer.jsp").forward(req, resp);
    }
}
