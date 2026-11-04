package uy.carga.mock;

import java.io.Serializable;
import lombok.Getter;
import uy.carga.domain.Company;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.UserRole;

/**
 * Usuario autenticado en la sesion HTTP.
 * En el frontoffice la identidad viene de gub.uy y profileId es de CitizenProfile.
 * En el backoffice profileId es el id de BackofficeUser, no de CitizenProfile.
 */
@Getter
public class SessionUser implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String SESSION_KEY = "sessionUser";

    private final Long profileId;
    private final String uid;
    private final String name;
    private final String email;
    private final String nationalId;
    private final String role;
    private final Long companyId;
    private final String companyName;

    // A mano y no con @AllArgsConstructor: Lombok ordena los parámetros como los campos, y con seis
    // String, mover un campo cambiaría qué dato va en cada parámetro sin un error de compilación
    public SessionUser(
            Long profileId,
            String uid,
            String name,
            String email,
            String nationalId,
            String role,
            Long companyId,
            String companyName) {
        this.profileId = profileId;
        this.uid = uid;
        this.name = name;
        this.email = email;
        this.nationalId = nationalId;
        this.role = role;
        this.companyId = companyId;
        this.companyName = companyName;
    }

    public static SessionUser from(CitizenProfile profile) {
        Company company = profile.getCompany();
        UserRole role = profile.getRole();
        return new SessionUser(
                profile.getId(),
                profile.getUid(),
                profile.getName(),
                profile.getEmail(),
                profile.getNationalId(),
                role == null ? null : role.name(),
                company == null ? null : company.getId(),
                company == null ? null : company.getName());
    }

    public String getHome() {
        // Antes del chequeo de companyId: AUTHORITY y ADMIN no tienen empresa, y si no
        // este método los mandaría a /profile/company. Los roles de siempre siguen igual.
        if (UserRole.AUTHORITY.name().equals(role) || UserRole.ADMIN.name().equals(role)) {
            return "/";
        }
        // El funcionario tampoco tiene empresa: se lo asigna el administrador sin una (RF-07)
        if (UserRole.OFFICIAL.name().equals(role)) {
            return "/official";
        }
        if (companyId == null || role == null) {
            return "/profile/company";
        }
        if (UserRole.DRIVER.name().equals(role)) {
            return "/driver";
        }
        return "/waybills";
    }
}
