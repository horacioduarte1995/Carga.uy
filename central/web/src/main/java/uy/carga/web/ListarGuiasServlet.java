package uy.carga.web;

import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import uy.carga.business.GuiaServiceLocal;
import uy.carga.mock.UsuarioSesion;

@WebServlet("/viajes")
public class ListarGuiasServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @EJB
    private GuiaServiceLocal guiaService;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        UsuarioSesion usuario = (UsuarioSesion) req.getSession().getAttribute(UsuarioSesion.SESSION_KEY);
        req.setAttribute("usuario", usuario);
        req.setAttribute("guias", guiaService.listarPorEmpresa(usuario.getEmpresaId()));
        req.getRequestDispatcher("/WEB-INF/jsp/listar-guias.jsp").forward(req, resp);
    }
}
