package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.logging.Logger;
import uy.carga.domain.LoginEvent;
import uy.carga.domain.CitizenProfile;
import uy.carga.integration.pdi.PdiGateway;
import uy.carga.integration.pdi.PdiLookup;

@Stateless
public class AuthServiceBean implements AuthServiceLocal {

    private static final Logger LOG = Logger.getLogger(AuthServiceBean.class.getName());

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Inject
    private PdiGateway pdi;

    @EJB
    private UserAssignmentServiceLocal assignments;

    public static final String PDI_LATER = "La PDI no respondió. Los datos de la DNIC se completan cuando vuelva a estar disponible.";
    public static final String MINOR = "La persona es menor de edad.";
    public static final String UNKNOWN_ID = "La DNIC no registra esa cédula. El perfil quedó con los datos de Keycloak.";
    // gub.uy: "La DNIC no registra esa cédula. El perfil quedó con los datos de gub.uy."
    private static final ZoneId MONTEVIDEO = ZoneId.of("America/Montevideo");

    @Override
    public CitizenProfile findByUid(String uid) {
        List<CitizenProfile> profiles = em.createQuery(
                        "SELECT p FROM CitizenProfile p WHERE p.uid = :uid", CitizenProfile.class)
                .setParameter("uid", uid)
                .getResultList();
        return profiles.isEmpty() ? null : profiles.get(0);
    }

    @Override
    public CitizenProfile relinkByNationalId(String uid, String nationalId) {
        if (nationalId == null || nationalId.isBlank()) {
            return null;
        }
        // Keycloak le da otro sub al usuario cuando se vuelve a importar el realm
        List<CitizenProfile> profiles = em.createQuery(
                        "SELECT p FROM CitizenProfile p WHERE p.nationalId = :nationalId ORDER BY p.id",
                        CitizenProfile.class)
                .setParameter("nationalId", nationalId)
                .getResultList();
        CitizenProfile profile = profiles.stream()
                .filter(p -> p.getRole() != null)
                .findFirst()
                .orElse(profiles.isEmpty() ? null : profiles.get(0));
        if (profile == null) {
            return null;
        }
        LOG.info("profile " + profile.getId() + " relinked from uid " + profile.getUid() + " to " + uid);
        profile.setUid(uid);
        return assignments.applyPending(profile);
    }

    @Override
    public CitizenProfile createProfile(String uid, String name, String email, String nationalId) {
        CitizenProfile profile = new CitizenProfile();
        profile.setUid(uid);
        profile.setName(name == null || name.isBlank() ? "Ciudadano" : name);
        profile.setEmail(email);
        profile.setNationalId(nationalId);
        // Sin cédula no hay a quién buscar. Si la PDI está caída, el perfil queda y el reintento
        // completa la fecha de nacimiento. Un menor queda grabado, pero el login no abre sesión.
        if (nationalId != null && !nationalId.isBlank()) {
            applyDnic(profile);
        }
        em.persist(profile);
        // Empresa y rol los dan el funcionario o el administrador por cédula, antes de que entre
        // (RF-07). Si no lo hicieron, entra sin rol y espera a que lo asocien
        return assignments.applyPending(profile);
    }

    @Override
    public CitizenProfile refreshPending(String uid) {
        CitizenProfile profile = findByUid(uid);
        if (profile != null && profile.isPdiPending() && profile.getNationalId() != null) {
            applyDnic(profile);
        }
        return profile;
    }

    @Override
    public void completePendingProfiles() {
        List<CitizenProfile> pending = em.createQuery(
                        "SELECT p FROM CitizenProfile p WHERE p.pdiPending = true", CitizenProfile.class)
                .setMaxResults(10)
                .getResultList();
        for (CitizenProfile profile : pending) {
            applyDnic(profile);
        }
    }

    private void applyDnic(CitizenProfile profile) {
        PdiLookup lookup = pdi.lookup(profile.getNationalId());
        if (lookup instanceof PdiLookup.Found found) {
            profile.setBirthDate(found.birthDate());
            profile.setSex(found.sex());
            profile.setNationality(found.nationality());
            profile.setBirthPlace(found.birthPlace());
            if (found.fullName() != null) {
                profile.setName(found.fullName());
            }
            profile.setPdiPending(false);
            profile.setPdiNotice(found.ofAge(LocalDate.now(MONTEVIDEO)) ? null : MINOR);
        } else if (lookup instanceof PdiLookup.NotFound) {
            profile.setPdiPending(false);
            profile.setPdiNotice(UNKNOWN_ID);
        } else if (lookup instanceof PdiLookup.Unavailable) {
            profile.setPdiPending(true);
            profile.setPdiNotice(PDI_LATER);
        }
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
}
