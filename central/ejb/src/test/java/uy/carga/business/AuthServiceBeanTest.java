package uy.carga.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import jakarta.persistence.EntityManager;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.List;
import org.junit.jupiter.api.Test;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.Company;
import uy.carga.domain.UserRole;
import uy.carga.persistence.CatalogDaoLocal;

class AuthServiceBeanTest {

    @Test
    void linkCompanyRechazaAdminYAuthoritySinModificarElPerfil() throws Exception {
        Company actual = company(4L, "Actual");
        Company otra = company(9L, "Otra");
        for (UserRole rol : List.of(UserRole.ADMIN, UserRole.AUTHORITY)) {
            CitizenProfile perfil = perfil(UserRole.CITIZEN, actual);
            AuthServiceBean servicio = servicio(perfil, otra);

            BusinessException error = assertThrows(BusinessException.class, () -> servicio.linkCompany(3L, 9L, rol));

            assertEquals("Rol no permitido.", error.getMessage());
            assertEquals(UserRole.CITIZEN, perfil.getRole());
            assertSame(actual, perfil.getCompany());
        }
    }

    @Test
    void linkCompanySigueAceptandoCiudadanoChoferYFuncionario() throws Exception {
        Company empresa = company(9L, "Acme");
        for (UserRole rol : List.of(UserRole.CITIZEN, UserRole.DRIVER, UserRole.OFFICIAL)) {
            CitizenProfile perfil = perfil(null, null);
            AuthServiceBean servicio = servicio(perfil, empresa);

            CitizenProfile resultado = servicio.linkCompany(3L, 9L, rol);

            assertSame(perfil, resultado);
            assertEquals(rol, perfil.getRole());
            assertSame(empresa, perfil.getCompany());
        }
    }

    private static AuthServiceBean servicio(CitizenProfile perfil, Company empresa) throws Exception {
        AuthServiceBean servicio = new AuthServiceBean();
        set(servicio, "em", em(perfil));
        set(servicio, "catalog", catalog(empresa));
        return servicio;
    }

    private static EntityManager em(CitizenProfile perfil) {
        return (EntityManager) Proxy.newProxyInstance(
                EntityManager.class.getClassLoader(),
                new Class<?>[] {EntityManager.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "find" -> perfil;
                    case "toString" -> "em";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private static CatalogDaoLocal catalog(Company empresa) {
        return (CatalogDaoLocal) Proxy.newProxyInstance(
                CatalogDaoLocal.class.getClassLoader(),
                new Class<?>[] {CatalogDaoLocal.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findCompany" -> empresa.getId().equals(args[0]) ? empresa : null;
                    case "toString" -> "catalog";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private static CitizenProfile perfil(UserRole role, Company company) {
        CitizenProfile perfil = new CitizenProfile();
        perfil.setUid("uid-ana");
        perfil.setName("Ana");
        perfil.setRole(role);
        perfil.setCompany(company);
        return perfil;
    }

    private static Company company(Long id, String name) {
        Company company = new Company();
        company.setId(id);
        company.setName(name);
        company.setRut("210000000000");
        return company;
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
