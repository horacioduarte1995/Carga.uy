package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Locale;
import uy.carga.business.Actor;
import uy.carga.business.CompanyNotificationServiceLocal;
import uy.carga.business.InboxCriteria;
import uy.carga.business.InboxTab;
import uy.carga.business.InspectionServiceLocal;
import uy.carga.business.CurrentIdentity;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.ResolutionDecision;
import uy.carga.domain.ViolationType;
import uy.carga.domain.InspectionException;

@RequestScoped
@Path("/inspection")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class InspectionRestResource {

    @EJB
    private InspectionServiceLocal inspection;

    @EJB
    private CompanyNotificationServiceLocal companyNotifications;

    @Inject
    private CurrentIdentity identity;

    @POST
    @Path("/cases/{id}/defense")
    public Response registerDefense(@PathParam("id") Long id, DefenseRequest pedido) {
        return execute(() -> {
            if (pedido == null) {
                throw InspectionException.invalidData("El pedido no tiene cuerpo.");
            }
            return Response.status(Response.Status.CREATED)
                    .entity(inspection.registerDefense(actor(), id, pedido.getTexto()))
                    .build();
        });
    }

    @GET
    @Path("/notifications")
    public Response listNotifications() {
        return execute(() -> Response.ok(companyNotifications.list(actor())).build());
    }

    @GET
    @Path("/notifications/unread")
    public Response unreadNotifications() {
        return execute(() -> Response.ok(companyNotifications.unread(actor())).build());
    }

    @POST
    @Path("/notifications/{id}/read")
    public Response markNotificationRead(@PathParam("id") Long id) {
        return execute(() -> Response.ok(companyNotifications.markRead(actor(), id)).build());
    }

    @GET
    @Path("/my-cases")
    public Response listMyCases() {
        return execute(() -> Response.ok(inspection.listMyCases(actor())).build());
    }

    @GET
    @Path("/my-cases/{id}")
    public Response getMyCase(@PathParam("id") Long id) {
        return execute(() -> Response.ok(inspection.getMyCase(actor(), id)).build());
    }

    @GET
    @Path("/inbox")
    public Response getInbox(
            @QueryParam("tab") String tab,
            @QueryParam("tipo") String tipo,
            @QueryParam("estado") String estado,
            @QueryParam("empresaId") String empresaId) {
        return execute(() -> Response.ok(inspection.getInbox(
                        actor(), new InboxCriteria(tab(tab), violation(tipo), status(estado), company(empresaId))))
                .build());
    }

    @GET
    @Path("/cases/{id}")
    public Response getCase(@PathParam("id") Long id) {
        return execute(() -> Response.ok(inspection.getCase(actor(), id)).build());
    }

    @POST
    @Path("/cases/{id}/resolution")
    public Response resolveCase(@PathParam("id") Long id, ResolutionRequest pedido) {
        return execute(() -> {
            if (pedido == null) {
                throw InspectionException.invalidData("El pedido no tiene cuerpo.");
            }
            return Response.ok(inspection.resolveCase(
                            actor(), id, decision(pedido.getDecision()), pedido.getFundamento(), pedido.getVersion()))
                    .build();
        });
    }

    private Actor actor() throws InspectionException {
        return identity.current();
    }

    private Response execute(Call llamada) {
        try {
            return llamada.respond();
        } catch (InspectionException ex) {
            return InspectionResponse.error(ex);
        }
    }

    static InboxTab tab(String value) throws InspectionException {
        if (value == null || value.isBlank()) {
            return InboxTab.BANDEJA;
        }
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "bandeja" -> InboxTab.BANDEJA;
            case "resueltos" -> InboxTab.RESUELTOS;
            default -> throw InspectionException.invalidData("La pestaña tiene que ser bandeja o resueltos.");
        };
    }

    static ViolationType violation(String value) throws InspectionException {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return ViolationType.valueOf(value.trim());
        } catch (IllegalArgumentException ex) {
            throw InspectionException.invalidData("El tipo de infracción no es válido.");
        }
    }

    static InspectionCaseStatus status(String value) throws InspectionException {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return InspectionCaseStatus.valueOf(value.trim());
        } catch (IllegalArgumentException ex) {
            throw InspectionException.invalidData("El estado no es válido.");
        }
    }

    static Long company(String value) throws InspectionException {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException ex) {
            throw InspectionException.invalidData("La empresa no es válida.");
        }
    }

    public static ResolutionDecision decision(String valor) throws InspectionException {
        if (valor == null || valor.isBlank()) {
            throw InspectionException.invalidData("La decisión es obligatoria.");
        }
        try {
            return ResolutionDecision.valueOf(valor.trim());
        } catch (IllegalArgumentException ex) {
            throw InspectionException.invalidData("La decisión tiene que ser CONFIRMAR o DESESTIMAR.");
        }
    }

    @FunctionalInterface
    private interface Call {
        Response respond() throws InspectionException;
    }
}
