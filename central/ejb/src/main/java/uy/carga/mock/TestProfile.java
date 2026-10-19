package uy.carga.mock;

import uy.carga.domain.RolUsuario;

/**
 * Usuarios fijos del login de prueba. CUC-04 lo reemplaza; no es el acceso real.
 */
public enum TestProfile {
    FUNCIONARIO("funcionario", "dev-funcionario", "Funcionario de prueba", RolUsuario.FUNCIONARIO, TestCompany.NONE),
    CIUDADANO_A("ciudadano-a", "dev-ciudadano-a", "Ciudadano empresa A", RolUsuario.CIUDADANO, TestCompany.A),
    CIUDADANO_B("ciudadano-b", "dev-ciudadano-b", "Ciudadano empresa B", RolUsuario.CIUDADANO, TestCompany.B),
    CHOFER("chofer", "dev-chofer", "Chofer empresa A", RolUsuario.CHOFER, TestCompany.A);

    private final String key;
    private final String uid;
    private final String name;
    private final RolUsuario role;
    private final TestCompany company;

    TestProfile(String key, String uid, String name, RolUsuario role, TestCompany company) {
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

    public RolUsuario getRole() {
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
