package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.List;
import java.util.logging.Logger;
import uy.carga.business.exception.NegocioException;
import uy.carga.domain.Empresa;
import uy.carga.domain.EventoInicioSesion;
import uy.carga.domain.PerfilCiudadano;
import uy.carga.domain.RolUsuario;
import uy.carga.persistence.CatalogoDaoLocal;

@Stateless
public class AuthServiceBean implements AuthServiceLocal {

    private static final Logger LOG = Logger.getLogger(AuthServiceBean.class.getName());

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @EJB
    private CatalogoDaoLocal catalogo;

    @Override
    public PerfilCiudadano buscarPorUid(String uid) {
        List<PerfilCiudadano> perfiles = em.createQuery(
                        "SELECT p FROM PerfilCiudadano p WHERE p.uid = :uid", PerfilCiudadano.class)
                .setParameter("uid", uid)
                .getResultList();
        return perfiles.isEmpty() ? null : perfiles.get(0);
    }

    @Override
    public PerfilCiudadano alta(String uid, String nombre, String email, String cedula) {
        // El caso de uso pide completar datos en DNIC. Ese servicio no esta
        // disponible en el entorno de pruebas, asi que el perfil queda con lo que trae gub.uy.
        LOG.info("Alta de perfil sin consulta a DNIC: el entorno de pruebas no expone ese servicio.");
        PerfilCiudadano perfil = new PerfilCiudadano();
        perfil.setUid(uid);
        perfil.setNombre(nombre == null || nombre.isBlank() ? "Ciudadano" : nombre);
        perfil.setEmail(email);
        perfil.setCedula(cedula);
        em.persist(perfil);
        return perfil;
    }

    @Override
    public PerfilCiudadano vincular(Long perfilId, Long empresaId, RolUsuario rol) throws NegocioException {
        PerfilCiudadano perfil = em.find(PerfilCiudadano.class, perfilId);
        if (perfil == null) {
            throw new NegocioException("No existe el perfil.");
        }
        Empresa empresa = catalogo.findEmpresa(empresaId);
        if (empresa == null) {
            throw new NegocioException("La empresa no existe.");
        }
        if (rol == null) {
            throw new NegocioException("Tenés que indicar un rol.");
        }
        perfil.setEmpresa(empresa);
        perfil.setRol(rol);
        return perfil;
    }

    @Override
    public void registrarEvento(String identificador, String resultado, String detalle) {
        EventoInicioSesion evento = new EventoInicioSesion();
        evento.setFechaHora(Instant.now());
        evento.setIdentificador(identificador);
        evento.setResultado(resultado);
        if (detalle != null && detalle.length() > 300) {
            detalle = detalle.substring(0, 300);
        }
        evento.setDetalle(detalle);
        em.persist(evento);
        LOG.info("Inicio de sesion " + resultado + " identificador=" + identificador);
    }

    @Override
    public List<Empresa> listarEmpresas() {
        return catalogo.listarEmpresas();
    }
}
