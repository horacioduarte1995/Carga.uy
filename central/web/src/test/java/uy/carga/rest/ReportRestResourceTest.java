package uy.carga.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.core.Response;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import uy.carga.business.Actor;
import uy.carga.business.ReportServiceLocal;
import uy.carga.business.dto.Granularity;
import uy.carga.business.dto.ReportFile;
import uy.carga.business.dto.ReportFilter;
import uy.carga.business.dto.ReportSummary;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.UserRole;
import uy.carga.mock.SessionUser;

/** Cómo el recurso arma el pedido y traduce las respuestas del servicio. El rol lo prueba el servicio. */
class ReportRestResourceTest {

    private final RecordingReports reports = new RecordingReports();
    private final ReportRestResource resource = resource(reports);

    @Test
    void withoutSessionIs401AndTheServiceIsNotCalled() {
        assertEquals(401, resource.summary(null, null, null, null, null, null, null, request(null)).getStatus());
        assertTrue(reports.calls.isEmpty());
    }

    @Test
    void theActorComesFromTheSessionAndTheParametersFromTheQuery() {
        Response response = resource.summary("3", "Montevideo", "2026-10-01", "2026-10-31", "week", "8", null,
                request(session(user("AUTHORITY"))));

        assertEquals(200, response.getStatus());
        assertEquals(new Actor("autoridad", UserRole.AUTHORITY, null), reports.actor);
        assertEquals(new ReportFilter(3L, "Montevideo", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), 8L),
                reports.filter);
        assertEquals(Granularity.WEEK, reports.granularity);
        // "hoy" lo pone el recurso, en hora de Uruguay: no una fecha que mande el cliente
        assertEquals(reports.today, LocalDate.now(ZoneId.of("America/Montevideo")));
    }

    @Test
    void emptyParametersMeanNoFilterAndMonthlyGrouping() {
        resource.summary("", " ", "", "", "", null, null, request(session(user("AUTHORITY"))));

        assertEquals(ReportFilter.none(), reports.filter);
        assertEquals(Granularity.MONTH, reports.granularity);
    }

    @Test
    void aRoleThatIsNotAuthorityIs403() {
        reports.denied = true;

        assertEquals(403, resource.summary(null, null, null, null, null, null, null, request(session(user("ADMIN")))).getStatus());
    }

    @Test
    void aBusinessErrorIs400() {
        reports.invalid = true;

        assertEquals(400,
                resource.summary(null, null, null, null, null, null, null, request(session(user("AUTHORITY")))).getStatus());
    }

    @Test
    void aBadlyWrittenParameterIs400AndTheServiceIsNotCalled() {
        HttpServletRequest request = request(session(user("AUTHORITY")));

        assertEquals(400, resource.summary("abc", null, null, null, null, null, null, request).getStatus());
        assertEquals(400, resource.summary(null, null, "01/10/2026", null, null, null, null, request).getStatus());
        assertEquals(400, resource.summary(null, null, null, "2026-13-40", null, null, null, request).getStatus());
        assertEquals(400, resource.summary(null, null, null, null, "YEAR", null, null, request).getStatus());
        assertEquals(400, resource.summary(null, null, null, null, null, "abc", null, request).getStatus());
        assertEquals(400, resource.summary(null, null, null, null, null, null, "abc", request).getStatus());
        assertTrue(reports.calls.isEmpty());
    }

    @Test
    void theParsersAcceptWhatTheScreenSends() throws BusinessException {
        assertNull(ReportRestResource.cargoType(null));
        assertEquals(5L, ReportRestResource.cargoType(" 5 "));
        assertEquals(8L, ReportRestResource.company(" 8 "));
        assertNull(ReportRestResource.company(" "));
        assertEquals(LocalDate.of(2026, 2, 28), ReportRestResource.date("from", "2026-02-28"));
        assertEquals(Granularity.MONTH, ReportRestResource.granularity("Month"));
        assertThrows(BusinessException.class, () -> ReportRestResource.date("to", "2026-02-30"));
    }

    @Test
    void exportWithoutSessionIs401AndTheServiceIsNotCalled() {
        assertEquals(401, resource.export("csv", null, null, null, null, null, null, null, null, request(null)).getStatus());
        assertTrue(reports.calls.isEmpty());
    }

    @Test
    void aCsvIsDownloadedAsAnAttachmentWithTheEmissionDateInTheName() {
        LocalDateTime before = LocalDateTime.now(ZoneId.of("America/Montevideo"));

        Response response = resource.export("csv", "3", "Montevideo", "2026-10-01", "2026-10-31", "month", null, null,
                null, request(session(user("AUTHORITY"))));

        LocalDateTime after = LocalDateTime.now(ZoneId.of("America/Montevideo"));
        assertEquals(200, response.getStatus());
        assertEquals("text/csv", response.getMediaType().getType() + "/" + response.getMediaType().getSubtype());
        assertTrue(response.getHeaderString("Content-Type").toLowerCase().contains("charset=utf-8"));
        assertTrue(response.getHeaderString("Content-Disposition")
                .matches("attachment; filename=\"indicadores-\\d{4}-\\d{2}-\\d{2}\\.csv\""),
                response.getHeaderString("Content-Disposition"));
        assertEquals("csv-bytes", new String((byte[]) response.getEntity(), StandardCharsets.UTF_8));
        // Los mismos parámetros que /summary, el actor de la sesión y la emisión en hora de Uruguay
        assertEquals(new ReportFilter(3L, "Montevideo", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31)),
                reports.filter);
        assertEquals(Granularity.MONTH, reports.granularity);
        assertEquals(new Actor("autoridad", UserRole.AUTHORITY, null), reports.actor);
        assertTrue(!reports.issuedAt.isBefore(before) && !reports.issuedAt.isAfter(after), "" + reports.issuedAt);
        // El nombre lleva la fecha de la emisión
        assertTrue(response.getHeaderString("Content-Disposition").contains(reports.issuedAt.toLocalDate().toString()));
    }

    @Test
    void aPdfIsDownloadedWithItsOwnContentType() {
        Response response = resource.export("pdf", null, null, null, null, null, null, null, null,
                request(session(user("AUTHORITY"))));

        assertEquals(200, response.getStatus());
        assertEquals("application/pdf", response.getHeaderString("Content-Type"));
        assertTrue(response.getHeaderString("Content-Disposition")
                .matches("attachment; filename=\"indicadores-\\d{4}-\\d{2}-\\d{2}\\.pdf\""));
        assertEquals(Granularity.MONTH, reports.granularity);
    }

    @Test
    void aMissingOrUnknownFormatIs400WithTheInvalidDataCode() {
        for (String format : new String[] {null, "", "xls"}) {
            Response response = resource.export(format, null, null, null, null, null, null, null, null,
                    request(session(user("AUTHORITY"))));

            assertEquals(400, response.getStatus(), String.valueOf(format));
            assertEquals("DATO_INVALIDO", ((InspectionError) response.getEntity()).getCodigo());
        }
    }

    @Test
    void exportAnswers403And400LikeSummary() {
        HttpServletRequest request = request(session(user("ADMIN")));
        reports.denied = true;
        Response denied = resource.export("csv", null, null, null, null, null, null, null, null, request);
        assertEquals(403, denied.getStatus());
        assertEquals("NO_AUTORIZADO", ((InspectionError) denied.getEntity()).getCodigo());

        reports.denied = false;
        reports.invalid = true;
        Response invalid = resource.export("csv", null, null, null, null, null, null, null, null, request);
        assertEquals(400, invalid.getStatus());
        assertEquals("DATO_INVALIDO", ((InspectionError) invalid.getEntity()).getCodigo());
    }

    @Test
    void exportWithABadlyWrittenParameterIs400AndTheServiceIsNotCalled() {
        HttpServletRequest request = request(session(user("AUTHORITY")));

        assertEquals(400, resource.export("csv", "abc", null, null, null, null, null, null, null, request).getStatus());
        assertEquals(400, resource.export("csv", null, null, "01/10/2026", null, null, null, null, null, request).getStatus());
        assertEquals(400, resource.export("csv", null, null, null, null, "YEAR", null, null, null, request).getStatus());
        assertEquals(400, resource.export("csv", null, null, null, null, null, null, "abc", null, request).getStatus());
        assertEquals(400, resource.export("csv", null, null, null, null, null, null, null, "xls", request).getStatus());
        assertTrue(reports.calls.isEmpty());
    }

    private static SessionUser user(String role) {
        return new SessionUser(1L, "autoridad", "Ana", "ana@example.com", null, role, null, null);
    }

    private static HttpServletRequest request(HttpSession session) {
        return fake(HttpServletRequest.class, (method, args) -> "getSession".equals(method) ? session : null);
    }

    private static HttpSession session(SessionUser user) {
        return fake(HttpSession.class, (method, args) ->
                "getAttribute".equals(method) && SessionUser.SESSION_KEY.equals(args[0]) ? user : null);
    }

    @SuppressWarnings("unchecked")
    private static <T> T fake(Class<T> type, BiFunction<String, Object[], Object> answer) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type},
                (proxy, method, args) -> answer.apply(method.getName(), args));
    }

    private static ReportRestResource resource(ReportServiceLocal service) {
        try {
            ReportRestResource resource = new ReportRestResource();
            Field field = ReportRestResource.class.getDeclaredField("reports");
            field.setAccessible(true);
            field.set(resource, service);
            return resource;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class RecordingReports implements ReportServiceLocal {

        private final List<String> calls = new ArrayList<>();
        private boolean denied;
        private boolean invalid;
        private Actor actor;
        private ReportFilter filter;
        private Granularity granularity;
        private LocalDate today;
        private LocalDateTime issuedAt;

        // El formato lo valida el servicio de verdad; acá se imita su regla para probar el 400
        @Override
        public ReportFile export(Actor actor, ReportFilter filter, Granularity granularity, String format,
                                 LocalDateTime issuedAt) throws AccessDeniedException, BusinessException {
            return export(actor, filter, granularity, format, null, issuedAt);
        }

        @Override
        public ReportFile export(Actor actor, ReportFilter filter, Granularity granularity, String format,
                                 String section, LocalDateTime issuedAt) throws AccessDeniedException, BusinessException {
            calls.add("export");
            this.actor = actor;
            this.filter = filter;
            this.granularity = granularity;
            this.issuedAt = issuedAt;
            if (denied) {
                throw new AccessDeniedException("Solo una autoridad puede ver los indicadores.");
            }
            if (invalid || format == null || !List.of("csv", "pdf").contains(format)) {
                throw new BusinessException("El formato tiene que ser csv o pdf.");
            }
            String type = "csv".equals(format) ? "text/csv; charset=UTF-8" : "application/pdf";
            return new ReportFile("csv-bytes".getBytes(StandardCharsets.UTF_8), type,
                    "indicadores-" + issuedAt.toLocalDate() + "." + format);
        }

        @Override
        public ReportSummary summary(Actor actor, ReportFilter filter, Granularity granularity, LocalDate today)
                throws AccessDeniedException, BusinessException {
            calls.add("summary");
            this.actor = actor;
            this.filter = filter;
            this.granularity = granularity;
            this.today = today;
            if (denied) {
                throw new AccessDeniedException("Solo una autoridad puede ver los indicadores.");
            }
            if (invalid) {
                throw new BusinessException("La fecha desde no puede ser posterior a la fecha hasta.");
            }
            return new ReportSummary(new ReportSummary.EnabledTotals(0, 0), List.of(), List.of(),
                    new ReportSummary.Infractions(null, null, null));
        }
    }
}
