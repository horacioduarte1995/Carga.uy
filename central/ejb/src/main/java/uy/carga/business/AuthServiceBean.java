package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.List;
import java.util.logging.Logger;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.Company;
import uy.carga.domain.LoginEvent;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.UserRole;
import uy.carga.persistence.CatalogDaoLocal;

@Stateless
public class AuthServiceBean implements AuthServiceLocal {

    private static final Logger LOG = Logger.getLogger(AuthServiceBean.class.getName());

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @EJB
    private CatalogDaoLocal catalog;

    @Override
    public CitizenProfile findByUid(String uid) {
        List<CitizenProfile> profiles = em.createQuery(
                        "SELECT p FROM CitizenProfile p WHERE p.uid = :uid", CitizenProfile.class)
                .setParameter("uid", uid)
                .getResultList();
        return profiles.isEmpty() ? null : profiles.get(0);
    }

    @Override
    public CitizenProfile createProfile(String uid, String name, String email, String nationalId) {
        // El caso de uso pide completar datos en DNIC. Ese servicio no esta
        // disponible en el entorno de pruebas, asi que el perfil queda con lo que trae gub.uy.
        LOG.info("Profile created without a DNIC lookup: the test environment does not expose that service.");
        CitizenProfile profile = new CitizenProfile();
        profile.setUid(uid);
        profile.setName(name == null || name.isBlank() ? "Ciudadano" : name);
        profile.setEmail(email);
        profile.setNationalId(nationalId);
        em.persist(profile);
        return profile;
    }

    @Override
    public CitizenProfile linkCompany(Long profileId, Long companyId, UserRole role) throws BusinessException {
        CitizenProfile profile = em.find(CitizenProfile.class, profileId);
        if (profile == null) {
            throw new BusinessException("No existe el perfil.");
        }
        Company company = catalog.findCompany(companyId);
        if (company == null) {
            throw new BusinessException("La empresa no existe.");
        }
        if (role == null) {
            throw new BusinessException("Tenés que indicar un rol.");
        }
        profile.setCompany(company);
        profile.setRole(role);
        return profile;
    }

    @Override
    public void recordLoginEvent(String identifier, String result, String detail) {
        LoginEvent event = new LoginEvent();
        event.setOccurredAt(Instant.now());
        event.setIdentifier(identifier);
        event.setResult(result);
        if (detail != null && detail.length() > 300) {
            detail = detail.substring(0, 300);
        }
        event.setDetail(detail);
        em.persist(event);
        LOG.info("Login " + result + " identifier=" + identifier);
    }

    @Override
    public List<Company> listCompanies() {
        return catalog.listCompanies();
    }
}
