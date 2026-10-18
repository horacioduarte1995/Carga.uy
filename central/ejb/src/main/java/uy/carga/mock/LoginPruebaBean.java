package uy.carga.mock;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import uy.carga.business.exception.NegocioException;
import uy.carga.domain.Empresa;
import uy.carga.domain.PerfilCiudadano;
import uy.carga.mock.PerfilPrueba.EmpresaPrueba;

/**
 * Crea, si no existen, los dos empresas y los cuatro usuarios de prueba, y devuelve la sesión.
 * La empresa A es la misma del seed de guías ({@code 214567890012}) cuando ya está cargada.
 */
@Stateless
public class LoginPruebaBean implements LoginPruebaLocal {

    static final String RUT_A = "214567890012";
    static final String RUT_B = "219876540013";

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public UsuarioSesion ingresar(String perfil) throws NegocioException {
        PerfilPrueba pedido = PerfilPrueba.de(perfil);
        if (pedido == null) {
            throw new NegocioException(
                    "Perfil de prueba desconocido. Usá funcionario, ciudadano-a, ciudadano-b o chofer.");
        }
        Empresa empresa = empresaDe(pedido.getEmpresa());
        return UsuarioSesion.desde(guardarPerfil(pedido, empresa));
    }

    private Empresa empresaDe(EmpresaPrueba cual) {
        if (cual == EmpresaPrueba.NINGUNA) {
            return null;
        }
        if (cual == EmpresaPrueba.A) {
            return asegurarEmpresa(RUT_A, "Transportes del Litoral S.A.", "12345");
        }
        return asegurarEmpresa(RUT_B, "Transportes del Este S.A.", "67890");
    }

    private Empresa asegurarEmpresa(String rut, String nombre, String nroRegistro) {
        List<Empresa> empresas = em.createQuery("SELECT e FROM Empresa e WHERE e.rut = :rut", Empresa.class)
                .setParameter("rut", rut)
                .getResultList();
        if (!empresas.isEmpty()) {
            return empresas.get(0);
        }
        Empresa empresa = new Empresa();
        empresa.setRut(rut);
        empresa.setNombre(nombre);
        empresa.setNroRegistro(nroRegistro);
        em.persist(empresa);
        em.flush();
        return empresa;
    }

    private PerfilCiudadano guardarPerfil(PerfilPrueba pedido, Empresa empresa) {
        List<PerfilCiudadano> perfiles = em.createQuery(
                        "SELECT p FROM PerfilCiudadano p WHERE p.uid = :uid", PerfilCiudadano.class)
                .setParameter("uid", pedido.getUid())
                .getResultList();
        PerfilCiudadano perfil = perfiles.isEmpty() ? new PerfilCiudadano() : perfiles.get(0);
        perfil.setUid(pedido.getUid());
        perfil.setNombre(pedido.getNombre());
        perfil.setEmail(pedido.getUid() + "@prueba.local");
        perfil.setRol(pedido.getRol());
        perfil.setEmpresa(empresa);
        if (perfil.getId() == null) {
            em.persist(perfil);
            em.flush();
        }
        return perfil;
    }
}
