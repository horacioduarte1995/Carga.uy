package uy.carga.mock;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import java.util.logging.Logger;
import uy.carga.domain.Chofer;
import uy.carga.domain.Empresa;
import uy.carga.domain.Rubro;
import uy.carga.domain.TipoCarga;
import uy.carga.domain.Vehiculo;

/**
 * Datos iniciales mock para desarrollo / demo de CUC-05.
 */
@Singleton
@Startup
public class DatosInicialesBean {

    private static final Logger LOG = Logger.getLogger(DatosInicialesBean.class.getName());

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @PostConstruct
    public void init() {
        Long count = em.createQuery("SELECT COUNT(e) FROM Empresa e", Long.class).getSingleResult();
        if (count != null && count > 0) {
            LOG.info("Datos iniciales ya cargados.");
            return;
        }

        Empresa empresa = new Empresa();
        empresa.setNombre("Transportes del Litoral S.A.");
        empresa.setRut("214567890012");
        empresa.setNroRegistro("12345");
        em.persist(empresa);

        Rubro agro = new Rubro();
        agro.setNombre("Agropecuario");
        em.persist(agro);

        Rubro ind = new Rubro();
        ind.setNombre("Industrial");
        em.persist(ind);

        Rubro comer = new Rubro();
        comer.setNombre("Comercial");
        em.persist(comer);

        TipoCarga arroz = new TipoCarga();
        arroz.setNombre("Arroz a granel");
        em.persist(arroz);

        TipoCarga madera = new TipoCarga();
        madera.setNombre("Madera");
        em.persist(madera);

        TipoCarga contenedor = new TipoCarga();
        contenedor.setNombre("Contenedor");
        em.persist(contenedor);

        Vehiculo v1 = new Vehiculo();
        v1.setEmpresa(empresa);
        v1.setMatricula("STP 4521");
        v1.setConfiguracion("Camion + semirremolque");
        v1.setPncNumero("PNC-1001");
        v1.setPncVigenteHasta(LocalDate.now().plusYears(1));
        v1.setItvVigenteHasta(LocalDate.now().plusMonths(8));
        em.persist(v1);

        Vehiculo v2 = new Vehiculo();
        v2.setEmpresa(empresa);
        v2.setMatricula("STP 9999");
        v2.setConfiguracion("Camion rígido");
        v2.setPncNumero("PNC-VENCIDO");
        v2.setPncVigenteHasta(LocalDate.now().minusDays(10));
        v2.setItvVigenteHasta(LocalDate.now().plusMonths(2));
        em.persist(v2);

        Chofer c1 = new Chofer();
        c1.setEmpresa(empresa);
        c1.setNombre("Juan Perez");
        c1.setCedula("12345678");
        em.persist(c1);

        Chofer c2 = new Chofer();
        c2.setEmpresa(empresa);
        c2.setNombre("Maria Gomez");
        c2.setCedula("87654321");
        em.persist(c2);

        LOG.info("Datos iniciales mock cargados (empresa id=" + empresa.getId() + ").");
    }
}
