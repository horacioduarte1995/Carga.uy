package uy.carga.mock;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.business.exception.NegocioException;
import uy.carga.domain.Empresa;
import uy.carga.domain.PerfilCiudadano;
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
    public UsuarioSesion signIn(String perfil) throws NegocioException {
        TestProfile pedido = TestProfile.from(perfil);
        if (pedido == null) {
            throw new NegocioException(
                    "Perfil de prueba desconocido. Usá funcionario, ciudadano-a, ciudadano-b o chofer.");
        }
        Empresa company = companyOf(pedido.getCompany());
        return UsuarioSesion.desde(saveProfile(pedido, company));
    }

    private Empresa companyOf(TestCompany cual) {
        if (cual == TestCompany.NONE) {
            return null;
        }
        if (cual == TestCompany.A) {
            return ensureCompany(RUT_A, "Transportes del Litoral S.A.", "12345");
        }
        return ensureCompany(RUT_B, "Transportes del Este S.A.", "67890");
    }

    private Empresa ensureCompany(String rut, String name, String registrationNumber) {
        List<Empresa> companies = em.createQuery("SELECT e FROM Empresa e WHERE e.rut = :rut", Empresa.class)
                .setParameter("rut", rut)
                .getResultList();
        if (!companies.isEmpty()) {
            return companies.get(0);
        }
        Empresa company = new Empresa();
        company.setRut(rut);
        company.setNombre(name);
        company.setNroRegistro(registrationNumber);
        em.persist(company);
        em.flush();
        return company;
    }

    private PerfilCiudadano saveProfile(TestProfile pedido, Empresa company) {
        List<PerfilCiudadano> perfiles = em.createQuery(
                        "SELECT p FROM PerfilCiudadano p WHERE p.uid = :uid", PerfilCiudadano.class)
                .setParameter("uid", pedido.getUid())
                .getResultList();
        PerfilCiudadano perfil = perfiles.isEmpty() ? new PerfilCiudadano() : perfiles.get(0);
        perfil.setUid(pedido.getUid());
        perfil.setNombre(pedido.getName());
        perfil.setEmail(pedido.getUid() + "@prueba.local");
        perfil.setRol(pedido.getRole());
        perfil.setEmpresa(company);
        if (perfil.getId() == null) {
            em.persist(perfil);
            em.flush();
        }
        return perfil;
    }
}
