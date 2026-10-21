package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import uy.carga.business.RouteServiceLocal;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.mock.SessionUser;

/**
 * GET /api/waybills/{id}/route: la ruta de un viaje en GeoJSON (R6). 401 sin sesión, 403 sin el
 * rol OFFICIAL, 404 si la Guía no existe.
 */
@Path("/waybills/{id}/route")
public class RouteResource {

    // El tipo de GeoJSON (RFC 7946, §12). También application/json, para un cliente que pida ese
    private static final String GEOJSON = "application/geo+json";

    @EJB
    private RouteServiceLocal routes;

    @GET
    @Produces({GEOJSON, MediaType.APPLICATION_JSON})
    public Response route(@PathParam("id") Long waybillId, @Context HttpServletRequest request) {
        // El AuthFilter deja pública toda /api, así que la sesión se mira acá
        HttpSession session = request.getSession(false);
        SessionUser user = session == null
                ? null
                : (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        if (user == null) {
            return Response.status(Response.Status.UNAUTHORIZED).build();
        }
        try {
            return routes.routeOf(waybillId, user)
                    .map(route -> Response.ok(route).build())
                    .orElseGet(() -> Response.status(Response.Status.NOT_FOUND).build());
        } catch (AccessDeniedException e) {
            return Response.status(Response.Status.FORBIDDEN).build();
        }
    }
}
