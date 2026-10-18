package uy.carga.it;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.hibernate.Session;
import uy.carga.business.Actor;
import uy.carga.business.FiscalizacionServiceLocal;
import uy.carga.domain.CasoFiscalizacion;
import uy.carga.domain.DecisionResolucion;
import uy.carga.domain.Empresa;
import uy.carga.domain.EstadoCasoFiscalizacion;
import uy.carga.domain.FiscalizacionException;
import uy.carga.domain.ParametroFiscalizacion;
import uy.carga.domain.TipoIncumplimiento;
import uy.carga.domain.Vehiculo;

/**
 * Arma casos para los tests. No usa el seed de desarrollo.
 */
@Stateless
public class FiscalizacionFixture {

    public static final String FUNDAMENTO = "Fundamento de prueba suficiente.";
    public static final String DESCARGO = "Descargo de prueba de la empresa.";

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @EJB
    private FiscalizacionServiceLocal fiscalizacion;

    public void plazo(int dias) {
        ParametroFiscalizacion parametro = em.find(ParametroFiscalizacion.class, ParametroFiscalizacion.ID);
        if (parametro == null) {
            parametro = new ParametroFiscalizacion();
            parametro.setId(ParametroFiscalizacion.ID);
            parametro.setPlazoDescargoDias(dias);
            em.persist(parametro);
        } else {
            parametro.setPlazoDescargoDias(dias);
        }
        em.flush();
    }

    public Long empresa() {
        String sufijo = Long.toUnsignedString(System.nanoTime());
        Empresa empresa = new Empresa();
        empresa.setNombre("Empresa IT " + sufijo);
        empresa.setRut(recortar("IT" + sufijo, 30));
        empresa.setNroRegistro(recortar(sufijo, 50));
        em.persist(empresa);
        em.flush();
        return empresa.getId();
    }

    public CasoArmado caso(
            Long empresaId, EstadoCasoFiscalizacion estado, TipoIncumplimiento tipo, LocalDate fecha) {
        Empresa empresa = em.find(Empresa.class, empresaId);
        Vehiculo vehiculo = new Vehiculo();
        vehiculo.setEmpresa(empresa);
        vehiculo.setMatricula(recortar("T" + Long.toUnsignedString(System.nanoTime()), 20));
        em.persist(vehiculo);
        CasoFiscalizacion caso = new CasoFiscalizacion();
        caso.setEmpresa(empresa);
        caso.setVehiculo(vehiculo);
        caso.setEstado(estado);
        caso.setTipo(tipo);
        caso.setFechaNotificacion(fecha);
        em.persist(caso);
        em.flush();
        return new CasoArmado(caso.getId(), caso.getVersion(), empresaId);
    }

    public CasoArmado casoNuevo(EstadoCasoFiscalizacion estado, TipoIncumplimiento tipo, LocalDate fecha) {
        return caso(empresa(), estado, tipo, fecha);
    }

    public EstadoCasoFiscalizacion estado(Long casoId) {
        return em.find(CasoFiscalizacion.class, casoId).getEstado();
    }

    public void rechazarInsertsDeAuditoria() {
        sql("""
                CREATE OR REPLACE FUNCTION fn_auditoria_fiscalizacion_falla_test()
                RETURNS trigger
                LANGUAGE plpgsql
                AS $$
                BEGIN
                    RAISE EXCEPTION 'falla forzada de auditoria';
                END;
                $$
                """);
        sql("DROP TRIGGER IF EXISTS trg_auditoria_fiscalizacion_falla_test ON auditoria_fiscalizacion");
        sql("""
                CREATE TRIGGER trg_auditoria_fiscalizacion_falla_test
                BEFORE INSERT ON auditoria_fiscalizacion
                FOR EACH ROW
                EXECUTE FUNCTION fn_auditoria_fiscalizacion_falla_test()
                """);
    }

    public void permitirInsertsDeAuditoria() {
        sql("DROP TRIGGER IF EXISTS trg_auditoria_fiscalizacion_falla_test ON auditoria_fiscalizacion");
    }

    public void actualizarAuditoria(Long auditoriaId) {
        em.createNativeQuery("UPDATE auditoria_fiscalizacion SET fundamento = 'alterado' WHERE id = :id")
                .setParameter("id", auditoriaId)
                .executeUpdate();
    }

    public void borrarAuditoria(Long auditoriaId) {
        em.createNativeQuery("DELETE FROM auditoria_fiscalizacion WHERE id = :id")
                .setParameter("id", auditoriaId)
                .executeUpdate();
    }

    /**
     * Dos resoluciones a la vez, fuera de la transacción de este método.
     * Cada una abre la suya. Devuelve {@code OK} o el código de error.
     */
    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public List<String> resolverEnParalelo(Actor actor, Long casoId, Long version) {
        CountDownLatch listos = new CountDownLatch(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<String>> futuros = List.of(
                    executor.submit(() -> resolver(actor, casoId, version, listos)),
                    executor.submit(() -> resolver(actor, casoId, version, listos)));
            List<String> resultados = new ArrayList<>();
            for (Future<String> futuro : futuros) {
                resultados.add(futuro.get(15, TimeUnit.SECONDS));
            }
            return resultados;
        } catch (Exception ex) {
            throw new IllegalStateException("No terminó la resolución en paralelo.", ex);
        } finally {
            executor.shutdownNow();
        }
    }

    private String resolver(Actor actor, Long casoId, Long version, CountDownLatch listos) {
        listos.countDown();
        try {
            if (!listos.await(10, TimeUnit.SECONDS)) {
                return "TIMEOUT";
            }
            fiscalizacion.resolverCaso(
                    actor, casoId, DecisionResolucion.CONFIRMAR, FUNDAMENTO, version);
            return "OK";
        } catch (FiscalizacionException ex) {
            return ex.getCodigo().name();
        } catch (RuntimeException ex) {
            return ex.getClass().getSimpleName();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return "INTERRUMPIDO";
        }
    }

    private void sql(String sentencia) {
        Session session = em.unwrap(Session.class);
        session.doWork(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute(sentencia);
            }
        });
    }

    private static String recortar(String valor, int maximo) {
        return valor.length() <= maximo ? valor : valor.substring(0, maximo);
    }
}
