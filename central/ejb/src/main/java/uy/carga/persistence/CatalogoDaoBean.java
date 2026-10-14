package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.domain.Chofer;
import uy.carga.domain.Empresa;
import uy.carga.domain.Rubro;
import uy.carga.domain.TipoCarga;
import uy.carga.domain.Vehiculo;

@Stateless
public class CatalogoDaoBean implements CatalogoDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public Empresa findEmpresa(Long id) {
        return em.find(Empresa.class, id);
    }

    @Override
    public Rubro findRubro(Long id) {
        return em.find(Rubro.class, id);
    }

    @Override
    public TipoCarga findTipoCarga(Long id) {
        return em.find(TipoCarga.class, id);
    }

    @Override
    public Vehiculo findVehiculo(Long id) {
        return em.find(Vehiculo.class, id);
    }

    @Override
    public Chofer findChofer(Long id) {
        return em.find(Chofer.class, id);
    }

    @Override
    public List<Rubro> listarRubros() {
        return em.createQuery("SELECT r FROM Rubro r ORDER BY r.nombre", Rubro.class).getResultList();
    }

    @Override
    public List<TipoCarga> listarTiposCarga() {
        return em.createQuery("SELECT t FROM TipoCarga t ORDER BY t.nombre", TipoCarga.class).getResultList();
    }

    @Override
    public List<Vehiculo> listarVehiculosPorEmpresa(Long empresaId) {
        return em.createQuery(
                        "SELECT v FROM Vehiculo v WHERE v.empresa.id = :empresaId ORDER BY v.matricula",
                        Vehiculo.class)
                .setParameter("empresaId", empresaId)
                .getResultList();
    }

    @Override
    public List<Chofer> listarChoferesPorEmpresa(Long empresaId) {
        return em.createQuery(
                        "SELECT c FROM Chofer c WHERE c.empresa.id = :empresaId ORDER BY c.nombre",
                        Chofer.class)
                .setParameter("empresaId", empresaId)
                .getResultList();
    }

    @Override
    public List<Empresa> listarEmpresas() {
        return em.createQuery("SELECT e FROM Empresa e ORDER BY e.nombre", Empresa.class).getResultList();
    }
}
