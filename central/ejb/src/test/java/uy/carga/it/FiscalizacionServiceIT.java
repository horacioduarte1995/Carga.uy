package uy.carga.it;

import jakarta.ejb.EJB;
import jakarta.ejb.EJBException;
import java.io.File;
import java.time.LocalDate;
import java.util.List;
import org.jboss.arquillian.container.test.api.Deployment;
import org.jboss.arquillian.junit5.ArquillianExtension;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.importer.ZipImporter;
import org.jboss.shrinkwrap.api.spec.JavaArchive;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import uy.carga.business.Actor;
import uy.carga.business.FiscalizacionServiceLocal;
import uy.carga.business.dto.CasoDetalle;
import uy.carga.domain.AccionAuditoria;
import uy.carga.domain.AuditoriaFiscalizacion;
import uy.carga.domain.CodigoFiscalizacion;
import uy.carga.domain.DecisionResolucion;
import uy.carga.domain.EstadoCasoFiscalizacion;
import uy.carga.domain.FiscalizacionException;
import uy.carga.domain.HistorialTransicion;
import uy.carga.domain.RolUsuario;
import uy.carga.domain.TipoIncumplimiento;
import uy.carga.persistence.AuditoriaFiscalizacionDaoLocal;
import uy.carga.persistence.HistorialTransicionDaoLocal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Corre en WildFly con el datasource CargaDS.
 * {@code mvn verify -Parq-remote} o {@code -Parq-managed}, desde {@code central/}.
 */
@ExtendWith(ArquillianExtension.class)
class FiscalizacionServiceIT {

    private static final String USUARIO_FUNCIONARIO = "funcionario-it";
    private static final String USUARIO_CIUDADANO = "ciudadano-it";

    @EJB
    private FiscalizacionServiceLocal fiscalizacion;

    @EJB
    private FiscalizacionFixture fixture;

    @EJB
    private AuditoriaFiscalizacionDaoLocal auditoriaDao;

    @EJB
    private HistorialTransicionDaoLocal historialDao;

    @Deployment
    static JavaArchive despliegue() {
        File jar = new File("target/central-ejb.jar");
        if (!jar.isFile()) {
            throw new IllegalStateException("No está " + jar.getAbsolutePath());
        }
        return ShrinkWrap.create(ZipImporter.class, "central-ejb.jar")
                .importFrom(jar)
                .as(JavaArchive.class)
                .addPackage(FiscalizacionServiceIT.class.getPackage());
    }

    @BeforeEach
    void plazoDeDiezDias() {
        fixture.plazo(10);
    }

    @Test
    void funcionarioResuelveYCiudadanoOChoferNo() throws FiscalizacionException {
        CasoArmado caso = enDescargo();
        CasoDetalle resuelto = fiscalizacion.resolverCaso(
                funcionario(), caso.id(), DecisionResolucion.CONFIRMAR, FiscalizacionFixture.FUNDAMENTO, caso.version());
        assertEquals(EstadoCasoFiscalizacion.CONFIRMADA, resuelto.getEstado());

        CasoArmado otro = enDescargo();
        assertEquals(CodigoFiscalizacion.NO_AUTORIZADO, codigo(() -> fiscalizacion.resolverCaso(
                new Actor(USUARIO_CIUDADANO, RolUsuario.CIUDADANO, otro.empresaId()),
                otro.id(), DecisionResolucion.CONFIRMAR, FiscalizacionFixture.FUNDAMENTO, otro.version())));
        assertEquals(CodigoFiscalizacion.NO_AUTORIZADO, codigo(() -> fiscalizacion.resolverCaso(
                new Actor("chofer-it", RolUsuario.CHOFER, otro.empresaId()),
                otro.id(), DecisionResolucion.DESESTIMAR, FiscalizacionFixture.FUNDAMENTO, otro.version())));
        assertEquals(EstadoCasoFiscalizacion.EN_DESCARGO, fixture.estado(otro.id()));
    }

    @Test
    void elCiudadanoDeLaEmpresaDueñaDescargaYElDeOtraEmpresaNo() throws FiscalizacionException {
        CasoArmado caso = notificada(LocalDate.now());
        Actor dueno = new Actor(USUARIO_CIUDADANO, RolUsuario.CIUDADANO, caso.empresaId());
        CasoDetalle descargo = fiscalizacion.registrarDescargo(dueno, caso.id(), FiscalizacionFixture.DESCARGO);
        assertEquals(EstadoCasoFiscalizacion.EN_DESCARGO, descargo.getEstado());
        assertEquals(FiscalizacionFixture.DESCARGO, descargo.getDescargo());

        CasoArmado ajeno = notificada(LocalDate.now());
        Long otraEmpresa = fixture.empresa();
        assertEquals(CodigoFiscalizacion.NO_AUTORIZADO, codigo(() -> fiscalizacion.registrarDescargo(
                new Actor("ciudadano-ajeno", RolUsuario.CIUDADANO, otraEmpresa),
                ajeno.id(), FiscalizacionFixture.DESCARGO)));
        assertEquals(EstadoCasoFiscalizacion.NOTIFICADA, fixture.estado(ajeno.id()));
    }

    @Test
    void elChoferDeLaEmpresaDueñaNoPresentaDescargo() {
        CasoArmado caso = notificada(LocalDate.now());
        assertEquals(CodigoFiscalizacion.NO_AUTORIZADO, codigo(() -> fiscalizacion.registrarDescargo(
                new Actor("chofer-dueno", RolUsuario.CHOFER, caso.empresaId()),
                caso.id(), FiscalizacionFixture.DESCARGO)));
        assertEquals(EstadoCasoFiscalizacion.NOTIFICADA, fixture.estado(caso.id()));
    }

    @Test
    void sinActorRespondeNoAutenticado() {
        CasoArmado caso = notificada(LocalDate.now());
        assertEquals(CodigoFiscalizacion.NO_AUTENTICADO,
                codigo(() -> fiscalizacion.registrarDescargo(null, caso.id(), FiscalizacionFixture.DESCARGO)));
        assertEquals(CodigoFiscalizacion.NO_AUTENTICADO,
                codigo(() -> fiscalizacion.resolverCaso(
                        null, caso.id(), DecisionResolucion.CONFIRMAR, FiscalizacionFixture.FUNDAMENTO, caso.version())));
    }

    @Test
    void fundamentoVacioNoCambiaElCasoNiAudita() {
        CasoArmado caso = enDescargo();
        assertEquals(CodigoFiscalizacion.DATO_INVALIDO, codigo(() -> fiscalizacion.resolverCaso(
                funcionario(), caso.id(), DecisionResolucion.CONFIRMAR, "   ", caso.version())));
        assertEquals(EstadoCasoFiscalizacion.EN_DESCARGO, fixture.estado(caso.id()));
        assertTrue(auditoriaDao.listarPorCaso(caso.id()).isEmpty());
        assertTrue(historialDao.listarPorCaso(caso.id()).isEmpty());
    }

    @Test
    void resolverDosVecesNoAgregaOtraAuditoria() throws FiscalizacionException {
        CasoArmado caso = enDescargo();
        CasoDetalle resuelto = fiscalizacion.resolverCaso(
                funcionario(), caso.id(), DecisionResolucion.CONFIRMAR, FiscalizacionFixture.FUNDAMENTO, caso.version());
        assertEquals(CodigoFiscalizacion.ESTADO_INVALIDO, codigo(() -> fiscalizacion.resolverCaso(
                funcionario(), caso.id(), DecisionResolucion.DESESTIMAR, FiscalizacionFixture.FUNDAMENTO, resuelto.getVersion())));
        assertEquals(1, auditoriaDao.listarPorCaso(caso.id()).size());
        assertEquals(1, historialDao.listarPorCaso(caso.id()).size());
        assertEquals(EstadoCasoFiscalizacion.CONFIRMADA, fixture.estado(caso.id()));
    }

    @Test
    void dosResolucionesALaVezDejanUnaSolaAuditoria() {
        CasoArmado caso = enDescargo();
        List<String> resultados = fixture.resolverEnParalelo(funcionario(), caso.id(), caso.version());
        assertEquals(1, resultados.stream().filter("OK"::equals).count(), resultados.toString());
        assertEquals(1, resultados.stream().filter(CodigoFiscalizacion.CONFLICTO_VERSION.name()::equals).count(),
                resultados.toString());
        assertEquals(EstadoCasoFiscalizacion.CONFIRMADA, fixture.estado(caso.id()));
        assertEquals(1, auditoriaDao.listarPorCaso(caso.id()).size());
        assertEquals(1, historialDao.listarPorCaso(caso.id()).size());
    }

    @Test
    void siFallaLaAuditoriaElEstadoNoCambia() {
        CasoArmado caso = enDescargo();
        fixture.rechazarInsertsDeAuditoria();
        try {
            assertThrows(EJBException.class, () -> fiscalizacion.resolverCaso(
                    funcionario(), caso.id(), DecisionResolucion.CONFIRMAR, FiscalizacionFixture.FUNDAMENTO, caso.version()));
            assertEquals(EstadoCasoFiscalizacion.EN_DESCARGO, fixture.estado(caso.id()));
            assertTrue(auditoriaDao.listarPorCaso(caso.id()).isEmpty());
            assertTrue(historialDao.listarPorCaso(caso.id()).isEmpty());
        } finally {
            fixture.permitirInsertsDeAuditoria();
        }
    }

    @Test
    void laAuditoriaYElHistorialGuardanQuienCuandoYLosEstados() throws FiscalizacionException {
        CasoArmado caso = notificada(LocalDate.now());
        fiscalizacion.registrarDescargo(
                new Actor(USUARIO_CIUDADANO, RolUsuario.CIUDADANO, caso.empresaId()),
                caso.id(),
                "  " + FiscalizacionFixture.DESCARGO + "  ");

        List<AuditoriaFiscalizacion> auditorias = auditoriaDao.listarPorCaso(caso.id());
        assertEquals(1, auditorias.size());
        AuditoriaFiscalizacion auditoria = auditorias.get(0);
        assertEquals(USUARIO_CIUDADANO, auditoria.getUsuario());
        assertEquals(AccionAuditoria.PRESENTAR_DESCARGO, auditoria.getAccion());
        assertEquals(FiscalizacionFixture.DESCARGO, auditoria.getFundamento());
        assertNotNull(auditoria.getFechaHora());
        assertEquals(caso.id(), auditoria.getCaso().getId());
        assertEquals(EstadoCasoFiscalizacion.NOTIFICADA, auditoria.getEstadoAnterior());
        assertEquals(EstadoCasoFiscalizacion.EN_DESCARGO, auditoria.getEstadoNuevo());

        List<HistorialTransicion> historial = historialDao.listarPorCaso(caso.id());
        assertEquals(1, historial.size());
        assertEquals(USUARIO_CIUDADANO, historial.get(0).getActor());
        assertNotNull(historial.get(0).getFecha());
        assertEquals(EstadoCasoFiscalizacion.NOTIFICADA, historial.get(0).getEstadoAnterior());
        assertEquals(EstadoCasoFiscalizacion.EN_DESCARGO, historial.get(0).getEstadoNuevo());
    }

    @Test
    void elTriggerRechazaUpdateYDeleteDeAuditoria() throws FiscalizacionException {
        CasoArmado caso = enDescargo();
        fiscalizacion.resolverCaso(
                funcionario(), caso.id(), DecisionResolucion.DESESTIMAR, FiscalizacionFixture.FUNDAMENTO, caso.version());
        Long auditoriaId = auditoriaDao.listarPorCaso(caso.id()).get(0).getId();

        assertThrows(EJBException.class, () -> fixture.actualizarAuditoria(auditoriaId));
        assertThrows(EJBException.class, () -> fixture.borrarAuditoria(auditoriaId));

        List<AuditoriaFiscalizacion> auditorias = auditoriaDao.listarPorCaso(caso.id());
        assertEquals(1, auditorias.size());
        assertEquals(FiscalizacionFixture.FUNDAMENTO, auditorias.get(0).getFundamento());
    }

    @Test
    void notificadaConPlazoVencidoSeResuelveYConPlazoVigenteNo() throws FiscalizacionException {
        CasoArmado vencido = notificada(LocalDate.now().minusDays(11));
        CasoDetalle resuelto = fiscalizacion.resolverCaso(
                funcionario(), vencido.id(), DecisionResolucion.DESESTIMAR, FiscalizacionFixture.FUNDAMENTO, vencido.version());
        assertEquals(EstadoCasoFiscalizacion.DESESTIMADA, resuelto.getEstado());
        assertEquals(AccionAuditoria.RESOLVER, auditoriaDao.listarPorCaso(vencido.id()).get(0).getAccion());

        CasoArmado vigente = notificada(LocalDate.now());
        assertEquals(CodigoFiscalizacion.PLAZO_VIGENTE, codigo(() -> fiscalizacion.resolverCaso(
                funcionario(), vigente.id(), DecisionResolucion.CONFIRMAR, FiscalizacionFixture.FUNDAMENTO, vigente.version())));
        assertEquals(EstadoCasoFiscalizacion.NOTIFICADA, fixture.estado(vigente.id()));
        assertTrue(auditoriaDao.listarPorCaso(vigente.id()).isEmpty());
    }

    private CasoArmado enDescargo() {
        return fixture.casoNuevo(
                EstadoCasoFiscalizacion.EN_DESCARGO, TipoIncumplimiento.DESVIO_DE_RUTA, LocalDate.now().minusDays(1));
    }

    private CasoArmado notificada(LocalDate fecha) {
        return fixture.casoNuevo(EstadoCasoFiscalizacion.NOTIFICADA, TipoIncumplimiento.EXCESO_CARGA, fecha);
    }

    private static Actor funcionario() {
        return new Actor(USUARIO_FUNCIONARIO, RolUsuario.FUNCIONARIO, null);
    }

    private static CodigoFiscalizacion codigo(Accion accion) {
        return assertThrows(FiscalizacionException.class, accion::ejecutar).getCodigo();
    }

    @FunctionalInterface
    private interface Accion {
        void ejecutar() throws FiscalizacionException;
    }
}
