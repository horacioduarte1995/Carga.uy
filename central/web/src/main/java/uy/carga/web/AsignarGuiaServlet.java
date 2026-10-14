package uy.carga.web;

import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import uy.carga.business.GuiaServiceLocal;
import uy.carga.business.exception.NegocioException;
import uy.carga.domain.Guia;
import uy.carga.mock.UsuarioSesion;

@WebServlet("/viajes/asignar")
public class AsignarGuiaServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @EJB
    private GuiaServiceLocal guiaService;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        UsuarioSesion usuario = (UsuarioSesion) req.getSession().getAttribute(UsuarioSesion.SESSION_KEY);
        try {
            Long guiaId = Long.valueOf(req.getParameter("id"));
            Guia guia = guiaService.obtener(guiaId);
            req.setAttribute("usuario", usuario);
            req.setAttribute("guia", guia);
            req.setAttribute("vehiculos", guiaService.listarVehiculosHabilitados(usuario.getEmpresaId(), guiaId));
            req.setAttribute("choferes", guiaService.listarChoferes(usuario.getEmpresaId()));
            req.getRequestDispatcher("/WEB-INF/jsp/asignar-guia.jsp").forward(req, resp);
        } catch (NegocioException | NumberFormatException ex) {
            resp.sendRedirect(req.getContextPath() + "/viajes?error=" + encode(ex.getMessage()));
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            Long guiaId = Long.valueOf(req.getParameter("guiaId"));
            Long vehiculoId = Long.valueOf(req.getParameter("vehiculoId"));
            Long choferId = Long.valueOf(req.getParameter("choferId"));
            guiaService.asignarVehiculoYChofer(guiaId, vehiculoId, choferId);
            resp.sendRedirect(req.getContextPath() + "/viajes?asignada=" + guiaId);
        } catch (NegocioException | NumberFormatException ex) {
            req.setAttribute("error", ex.getMessage());
            doGet(req, resp);
        }
    }

    private String encode(String msg) {
        return msg == null ? "" : msg.replace(' ', '+');
    }
}
