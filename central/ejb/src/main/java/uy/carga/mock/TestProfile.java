package uy.carga.mock;

import uy.carga.domain.UserRole;

/**
 * Usuarios fijos del login de prueba. CUC-04 lo reemplaza; no es el acceso real.
 */
public enum TestProfile {
    FUNCIONARIO("funcionario", "dev-funcionario", "Funcionario de prueba", UserRole.OFFICIAL, TestCompany.NONE),
    CIUDADANO_A("ciudadano-a", "dev-ciudadano-a", "Ciudadano empresa A", UserRole.CITIZEN, TestCompany.A),
    CIUDADANO_B("ciudadano-b", "dev-ciudadano-b", "Ciudadano empresa B", UserRole.CITIZEN, TestCompany.B),
    CHOFER("chofer", "dev-chofer", "Chofer empresa A", UserRole.DRIVER, TestCompany.A);

    private final String key;
    private final String uid;
    private final String name;
    private final UserRole role;
    private final TestCompany company;

    TestProfile(String key, String uid, String name, UserRole role, TestCompany company) {
        this.key = key;
        this.uid = uid;
        this.name = name;
        this.role = role;
        this.company = company;
    }

    public static TestProfile from(String key) {
        if (key == null) {
            return null;
        }
        for (TestProfile perfil : values()) {
            if (perfil.key.equals(key)) {
                return perfil;
            }
        }
        return null;
    }

    public String getKey() {
        return key;
    }

    public String getUid() {
        return uid;
    }

    public String getName() {
        return name;
    }

    public UserRole getRole() {
        return role;
    }

    public TestCompany getCompany() {
        return company;
    }

    public enum TestCompany {
        NONE,
        A,
        B
    }
}
