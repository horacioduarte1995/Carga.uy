package uy.carga.rest;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.PreMatching;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.ext.Provider;
import uy.carga.business.Actor;
import uy.carga.domain.FiscalizacionException;
import uy.carga.mock.UsuarioSesion;

/**
 * Solo los paths de fiscalización. El resto de {@code /api} sigue como está.
 * Sin sesión responde 401. El actor sale de la sesión, nunca del pedido del cliente.
 */
@Provider
@PreMatching
public class FiscalizacionAuthFilter implements ContainerRequestFilter {

    @Context
    private HttpServletRequest request;

    @Override
    public void filter(ContainerRequestContext ctx) {
        if (!FiscalizacionIdentidad.aplica(ctx.getUriInfo().getPath())) {
            return;
        }
        HttpSession session = request.getSession(false);
        UsuarioSesion usuario = session == null
                ? null
                : (UsuarioSesion) session.getAttribute(UsuarioSesion.SESSION_KEY);
        Actor actor = FiscalizacionIdentidad.desde(usuario);
        if (actor == null) {
            ctx.abortWith(FiscalizacionRespuesta.error(FiscalizacionException.noAutenticado()));
            return;
        }
        request.setAttribute(Actor.ATRIBUTO, actor);
    }
}
