package uy.carga.web;

import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import uy.carga.business.AuthServiceLocal;
import uy.carga.business.exception.NegocioException;
import uy.carga.domain.PerfilCiudadano;
import uy.carga.domain.RolUsuario;
import uy.carga.mock.UsuarioSesion;

@WebServlet("/perfil/empresa")
public class VincularEmpresaServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @EJB
    private AuthServiceLocal auth;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        UsuarioSesion usuario = usuario(req);
        if (usuario.getEmpresaId() != null && usuario.getRol() != null) {
            resp.sendRedirect(req.getContextPath() + usuario.getHome());
            return;
        }
        req.setAttribute("empresas", auth.listarEmpresas());
        req.getRequestDispatcher("/WEB-INF/jsp/vincular-empresa.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        UsuarioSesion usuario = usuario(req);
        try {
            Long empresaId = Long.valueOf(req.getParameter("empresaId"));
            RolUsuario rol = RolUsuario.valueOf(req.getParameter("rol"));
            PerfilCiudadano perfil = auth.vincular(usuario.getPerfilId(), empresaId, rol);
            UsuarioSesion actualizado = UsuarioSesion.desde(perfil);
            req.getSession().setAttribute(UsuarioSesion.SESSION_KEY, actualizado);
            resp.sendRedirect(req.getContextPath() + actualizado.getHome());
        } catch (NegocioException | IllegalArgumentException ex) {
            req.setAttribute("error", ex.getMessage());
            req.setAttribute("empresas", auth.listarEmpresas());
            req.getRequestDispatcher("/WEB-INF/jsp/vincular-empresa.jsp").forward(req, resp);
        }
    }

    private static UsuarioSesion usuario(HttpServletRequest req) {
        return (UsuarioSesion) req.getSession().getAttribute(UsuarioSesion.SESSION_KEY);
    }
}
