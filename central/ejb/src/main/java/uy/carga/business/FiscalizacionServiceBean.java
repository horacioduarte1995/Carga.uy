package uy.carga.business;

import jakarta.annotation.Resource;
import jakarta.ejb.EJB;
import jakarta.ejb.EJBException;
import jakarta.ejb.SessionContext;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.OptimisticLockException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import uy.carga.business.dto.CasoDetalle;
import uy.carga.business.dto.CasoResumen;
import uy.carga.domain.AccionAuditoria;
import uy.carga.domain.AuditoriaFiscalizacion;
import uy.carga.domain.CasoFiscalizacion;
import uy.carga.domain.DecisionResolucion;
import uy.carga.domain.Descargo;
import uy.carga.domain.EstadoCasoFiscalizacion;
import uy.carga.domain.FechaNotificacionCaso;
import uy.carga.domain.FiscalizacionException;
import uy.carga.domain.HistorialTransicion;
import uy.carga.domain.PlazoDescargo;
import uy.carga.domain.TextosFiscalizacion;
import uy.carga.domain.TransicionCaso;
import uy.carga.persistence.AuditoriaFiscalizacionDaoLocal;
import uy.carga.persistence.CasoFiscalizacionDaoLocal;
import uy.carga.persistence.DescargoDaoLocal;
import uy.carga.persistence.HistorialTransicionDaoLocal;
import uy.carga.persistence.ParametroFiscalizacionDaoLocal;

@Stateless
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class FiscalizacionServiceBean implements FiscalizacionServiceLocal {

    @Resource
    private SessionContext sessionContext;

    @EJB
    private CasoFiscalizacionDaoLocal casoDao;

    @EJB
    private DescargoDaoLocal descargoDao;

    @EJB
    private HistorialTransicionDaoLocal historialDao;

    @EJB
    private AuditoriaFiscalizacionDaoLocal auditoriaDao;

    @EJB
    private ParametroFiscalizacionDaoLocal parametroDao;

    @Override
    public CasoDetalle registrarDescargo(Actor actor, Long casoId, String texto) throws FiscalizacionException {
        AutorizacionFiscalizacion.ciudadano(actor);
        CasoFiscalizacion caso = buscar(casoId);
        AutorizacionFiscalizacion.empresaDelCaso(actor, empresaId(caso));
        String normalizado = TextosFiscalizacion.descargo(texto);
        EstadoCasoFiscalizacion anterior = caso.getEstado();
        EstadoCasoFiscalizacion nuevo = TransicionCaso.transicionar(
                anterior, EstadoCasoFiscalizacion.EN_DESCARGO, plazoVigente(caso));
        if (descargoDao.findPorCaso(caso.getId()) != null) {
            throw FiscalizacionException.estadoInvalido();
        }
        caso.setEstado(nuevo);
        Descargo descargo = new Descargo();
        descargo.setCaso(caso);
        descargo.setTexto(normalizado);
        guardar(descargo, caso, anterior, nuevo, actor, AccionAuditoria.PRESENTAR_DESCARGO, normalizado);
        return detalle(caso, normalizado);
    }

    @Override
    public List<CasoResumen> listarMisCasos(Actor actor) throws FiscalizacionException {
        AutorizacionFiscalizacion.ciudadano(actor);
        if (actor.getEmpresaId() == null) {
            throw FiscalizacionException.noAutorizado();
        }
        return casoDao.listarPorEmpresa(actor.getEmpresaId()).stream().map(this::resumen).toList();
    }

    @Override
    public CasoDetalle obtenerMiCaso(Actor actor, Long casoId) throws FiscalizacionException {
        AutorizacionFiscalizacion.ciudadano(actor);
        CasoFiscalizacion caso = buscar(casoId);
        AutorizacionFiscalizacion.empresaDelCaso(actor, empresaId(caso));
        return detalle(caso);
    }

    @Override
    public List<CasoResumen> obtenerBandeja(Actor actor) throws FiscalizacionException {
        AutorizacionFiscalizacion.funcionario(actor);
        List<CasoFiscalizacion> candidatos = casoDao.listarPorEstados(
                List.of(EstadoCasoFiscalizacion.NOTIFICADA, EstadoCasoFiscalizacion.EN_DESCARGO));
        return BandejaFiscalizacion.seleccionar(candidatos, diasPlazo(), LocalDate.now()).stream()
                .map(this::resumen)
                .toList();
    }

    @Override
    public CasoDetalle obtenerCaso(Actor actor, Long casoId) throws FiscalizacionException {
        AutorizacionFiscalizacion.funcionario(actor);
        return detalle(buscar(casoId));
    }

    @Override
    public CasoDetalle resolverCaso(
            Actor actor, Long casoId, DecisionResolucion decision, String fundamento, Long version)
            throws FiscalizacionException {
        AutorizacionFiscalizacion.funcionario(actor);
        if (decision == null) {
            throw FiscalizacionException.datoInvalido("La decisión es obligatoria.");
        }
        String normalizado = TextosFiscalizacion.fundamento(fundamento);
        if (version == null) {
            throw FiscalizacionException.datoInvalido("La versión es obligatoria.");
        }
        CasoFiscalizacion caso = buscar(casoId);
        VersionCaso.exigir(version, caso.getVersion());
        EstadoCasoFiscalizacion anterior = caso.getEstado();
        EstadoCasoFiscalizacion nuevo = TransicionCaso.transicionar(
                anterior, decision.estadoDestino(), plazoVigente(caso));
        caso.setEstado(nuevo);
        guardar(null, caso, anterior, nuevo, actor, AccionAuditoria.RESOLVER, normalizado);
        return detalle(caso);
    }

    private void guardar(
            Descargo descargo,
            CasoFiscalizacion caso,
            EstadoCasoFiscalizacion anterior,
            EstadoCasoFiscalizacion nuevo,
            Actor actor,
            AccionAuditoria accion,
            String fundamento) throws FiscalizacionException {
        Instant ahora = Instant.now();
        HistorialTransicion historial = new HistorialTransicion();
        historial.setCaso(caso);
        historial.setEstadoAnterior(anterior);
        historial.setEstadoNuevo(nuevo);
        historial.setFecha(ahora);
        historial.setActor(actor.getUsuarioId());
        AuditoriaFiscalizacion auditoria = new AuditoriaFiscalizacion();
        auditoria.setCaso(caso);
        auditoria.setUsuario(actor.getUsuarioId());
        auditoria.setAccion(accion);
        auditoria.setFundamento(fundamento);
        auditoria.setFechaHora(ahora);
        auditoria.setEstadoAnterior(anterior);
        auditoria.setEstadoNuevo(nuevo);
        try {
            if (descargo != null) {
                descargoDao.guardar(descargo);
            }
            historialDao.guardar(historial);
            auditoriaDao.guardar(auditoria);
        } catch (OptimisticLockException ex) {
            throw conflictoDeVersion();
        } catch (EJBException ex) {
            if (esConflicto(ex)) {
                throw conflictoDeVersion();
            }
            throw ex;
        }
    }

    private FiscalizacionException conflictoDeVersion() {
        sessionContext.setRollbackOnly();
        return FiscalizacionException.conflictoVersion();
    }

    private static boolean esConflicto(Throwable error) {
        Throwable actual = error;
        while (actual != null) {
            if (actual instanceof OptimisticLockException) {
                return true;
            }
            actual = actual.getCause();
        }
        return false;
    }

    private boolean plazoVigente(CasoFiscalizacion caso) {
        if (caso.getEstado() != EstadoCasoFiscalizacion.NOTIFICADA) {
            return false;
        }
        LocalDate fecha = FechaNotificacionCaso.de(caso);
        if (fecha == null) {
            throw new IllegalStateException("El caso notificado no tiene fecha de notificación.");
        }
        return PlazoDescargo.vigente(fecha, diasPlazo(), LocalDate.now());
    }

    private int diasPlazo() {
        Integer dias = parametroDao.plazoDescargoDias();
        if (dias == null) {
            throw new IllegalStateException("Falta el parámetro de plazo de descargo.");
        }
        return dias;
    }

    private CasoFiscalizacion buscar(Long casoId) throws FiscalizacionException {
        if (casoId == null) {
            throw FiscalizacionException.casoNoEncontrado();
        }
        CasoFiscalizacion caso = casoDao.find(casoId);
        if (caso == null) {
            throw FiscalizacionException.casoNoEncontrado();
        }
        return caso;
    }

    private CasoDetalle detalle(CasoFiscalizacion caso) {
        Descargo descargo = descargoDao.findPorCaso(caso.getId());
        return detalle(caso, descargo == null ? null : descargo.getTexto());
    }

    private CasoDetalle detalle(CasoFiscalizacion caso, String textoDescargo) {
        return new CasoDetalle(
                caso.getId(),
                caso.getTipo(),
                caso.getEstado(),
                caso.getVersion(),
                empresaId(caso),
                vehiculoId(caso),
                FechaNotificacionCaso.de(caso),
                textoDescargo);
    }

    private CasoResumen resumen(CasoFiscalizacion caso) {
        return new CasoResumen(
                caso.getId(),
                caso.getTipo(),
                caso.getEstado(),
                caso.getVersion(),
                empresaId(caso),
                vehiculoId(caso),
                FechaNotificacionCaso.de(caso));
    }

    private static Long empresaId(CasoFiscalizacion caso) {
        return caso.getEmpresa() == null ? null : caso.getEmpresa().getId();
    }

    private static Long vehiculoId(CasoFiscalizacion caso) {
        return caso.getVehiculo() == null ? null : caso.getVehiculo().getId();
    }
}
