package uy.carga.mock;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.Company;
import uy.carga.mock.TestProfile.TestCompany;

/**
 * Crea, si no existen, los dos empresas y los cuatro usuarios de prueba, y devuelve la sesión.
 * La empresa A es la misma del seed de guías ({@code 214567890012}) cuando ya está cargada.
 */
@Stateless
public class TestLoginBean implements TestLoginLocal {

    static final String RUT_A = "214567890012";
    static final String RUT_B = "219876540013";

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public SessionUser signIn(String perfil) throws BusinessException {
        TestProfile pedido = TestProfile.from(perfil);
        if (pedido == null) {
            throw new BusinessException(
                    "Perfil de prueba desconocido. Usá funcionario, ciudadano-a, ciudadano-b o chofer.");
        }
        Company company = companyOf(pedido.getCompany());
        return SessionUser.from(saveProfile(pedido, company));
    }

    private Company companyOf(TestCompany cual) {
        if (cual == TestCompany.NONE) {
            return null;
        }
        if (cual == TestCompany.A) {
            return ensureCompany(RUT_A, "Transportes del Litoral S.A.", "12345");
        }
        return ensureCompany(RUT_B, "Transportes del Este S.A.", "67890");
    }

    private Company ensureCompany(String rut, String name, String registrationNumber) {
        List<Company> companies = em.createQuery("SELECT e FROM Company e WHERE e.rut = :rut", Company.class)
                .setParameter("rut", rut)
                .getResultList();
        if (!companies.isEmpty()) {
            return companies.get(0);
        }
        Company company = new Company();
        company.setRut(rut);
        company.setName(name);
        company.setRegistrationNumber(registrationNumber);
        em.persist(company);
        em.flush();
        return company;
    }

    private CitizenProfile saveProfile(TestProfile pedido, Company company) {
        List<CitizenProfile> perfiles = em.createQuery(
                        "SELECT p FROM CitizenProfile p WHERE p.uid = :uid", CitizenProfile.class)
                .setParameter("uid", pedido.getUid())
                .getResultList();
        CitizenProfile perfil = perfiles.isEmpty() ? new CitizenProfile() : perfiles.get(0);
        perfil.setUid(pedido.getUid());
        perfil.setName(pedido.getName());
        perfil.setEmail(pedido.getUid() + "@prueba.local");
        perfil.setRole(pedido.getRole());
        perfil.setCompany(company);
        // La cédula de Juan Perez (InitialDataBean), chofer del STP 4521. El login de prueba
        // del móvil la usa para emitir el token; gub.uy no entrega una cédula en este ambiente.
        if (pedido == TestProfile.CHOFER) {
            perfil.setNationalId("12345678");
        }
        if (perfil.getId() == null) {
            em.persist(perfil);
            em.flush();
        }
        return perfil;
    }
}
