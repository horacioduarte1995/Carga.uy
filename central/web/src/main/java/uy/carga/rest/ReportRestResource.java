package uy.carga.rest;

import jakarta.ejb.EJB;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;
import uy.carga.business.Actor;
import uy.carga.business.ReportServiceLocal;
import uy.carga.business.dto.Granularity;
import uy.carga.business.dto.ReportFile;
import uy.carga.business.dto.ReportFilter;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.mock.SessionUser;

/**
 * Indicadores de fiscalización (RF-11). La sesión la mira el recurso porque {@code AuthFilter}
 * deja pública toda {@code /api}; el rol lo valida el servicio (AD-05), no este recurso.
 * Los parámetros llegan como texto y se convierten acá: un valor mal escrito es un 400 y no el 404
 * que da Jakarta REST cuando falla la conversión de un parámetro.
 */
@Path("/reports")
@Produces(MediaType.APPLICATION_JSON)
public class ReportRestResource {

    private static final ZoneId URUGUAY = ZoneId.of("America/Montevideo");

    @EJB
    private ReportServiceLocal reports;

    @GET
    @Path("/summary")
    public Response summary(
            @QueryParam("cargoTypeId") String cargoTypeId,
            @QueryParam("department") String department,
            @QueryParam("from") String from,
            @QueryParam("to") String to,
            @QueryParam("granularity") String granularity,
            @QueryParam("companyId") String companyId,
            @QueryParam("vehicleCompanyId") String vehicleCompanyId,
            @Context HttpServletRequest request) {
        return call(request, actor -> {
            ReportFilter filter = filter(cargoTypeId, department, from, to, companyId, vehicleCompanyId);
            return Response.ok(reports.summary(actor, filter, granularity(granularity),
                    LocalDate.now(URUGUAY))).build();
        });
    }

    /**
     * El mismo reporte como archivo, con los mismos parámetros que /summary más format (csv o pdf).
     * El formato lo valida el servicio: un formato ausente o desconocido es un 400.
     */
    @GET
    @Path("/export")
    @Produces({"text/csv", "application/pdf", MediaType.APPLICATION_JSON})
    public Response export(
            @QueryParam("format") String format,
            @QueryParam("cargoTypeId") String cargoTypeId,
            @QueryParam("department") String department,
            @QueryParam("from") String from,
            @QueryParam("to") String to,
            @QueryParam("granularity") String granularity,
            @QueryParam("companyId") String companyId,
            @QueryParam("vehicleCompanyId") String vehicleCompanyId,
            @QueryParam("section") String section,
            @Context HttpServletRequest request) {
        return call(request, actor -> {
            ReportFilter filter = filter(cargoTypeId, department, from, to, companyId, vehicleCompanyId);
            ReportFile file = reports.export(actor, filter, granularity(granularity), format, section(section),
                    LocalDateTime.now(URUGUAY));
            return Response.ok(file.content())
                    .type(file.contentType())
                    .header("Content-Disposition", "attachment; filename=\"" + file.fileName() + "\"")
                    .build();
        });
    }

    private static ReportFilter filter(String cargoTypeId, String department, String from, String to,
                                       String companyId, String vehicleCompanyId) throws BusinessException {
        return new ReportFilter(cargoType(cargoTypeId), department, date("from", from), date("to", to),
                company(companyId), company(vehicleCompanyId));
    }

    private Response call(HttpServletRequest request, Call call) {
        Actor actor = actor(request);
        if (actor == null) {
            return error(Response.Status.UNAUTHORIZED, InspectionErrorCode.NO_AUTENTICADO.name(), "Sesion requerida.");
        }
        try {
            return call.run(actor);
        } catch (AccessDeniedException e) {
            return error(Response.Status.FORBIDDEN, InspectionErrorCode.NO_AUTORIZADO.name(), e.getMessage());
        } catch (BusinessException e) {
            return error(Response.Status.BAD_REQUEST, InspectionErrorCode.DATO_INVALIDO.name(), e.getMessage());
        }
    }

    private static Actor actor(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        SessionUser user = session == null ? null : (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        return InspectionIdentity.from(user);
    }

    // Un parámetro vacío es lo mismo que no mandarlo: el formulario manda "" para "Todos"
    static Long cargoType(String value) throws BusinessException {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException e) {
            throw new BusinessException("El tipo de carga no es válido.");
        }
    }

    static Long company(String value) throws BusinessException {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException e) {
            throw new BusinessException("La empresa no es válida.");
        }
    }

    static String section(String value) throws BusinessException {
        if (value == null || value.isBlank()) {
            return null;
        }
        String name = value.trim().toLowerCase(Locale.ROOT);
        if (!name.equals("companies") && !name.equals("vehicles")) {
            throw new BusinessException("El listado tiene que ser companies o vehicles.");
        }
        return name;
    }

    static LocalDate date(String name, String value) throws BusinessException {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeException e) {
            throw new BusinessException("La fecha " + name + " tiene que ser yyyy-MM-dd.");
        }
    }

    static Granularity granularity(String value) throws BusinessException {
        if (value == null || value.isBlank()) {
            return Granularity.MONTH;
        }
        try {
            return Granularity.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException("La agrupación tiene que ser DAY, WEEK o MONTH.");
        }
    }

    private static Response error(Response.Status status, String codigo, String mensaje) {
        InspectionError body = new InspectionError();
        body.setCodigo(codigo);
        body.setMensaje(mensaje);
        return Response.status(status).type(MediaType.APPLICATION_JSON).entity(body).build();
    }

    @FunctionalInterface
    private interface Call {
        Response run(Actor actor) throws AccessDeniedException, BusinessException;
    }
}
