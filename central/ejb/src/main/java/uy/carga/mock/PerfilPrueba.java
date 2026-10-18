package uy.carga.mock;

import uy.carga.domain.RolUsuario;

/**
 * Usuarios fijos del login de prueba. CUC-04 lo reemplaza; no es el acceso real.
 */
public enum PerfilPrueba {
    FUNCIONARIO("funcionario", "dev-funcionario", "Funcionario de prueba", RolUsuario.FUNCIONARIO, EmpresaPrueba.NINGUNA),
    CIUDADANO_A("ciudadano-a", "dev-ciudadano-a", "Ciudadano empresa A", RolUsuario.CIUDADANO, EmpresaPrueba.A),
    CIUDADANO_B("ciudadano-b", "dev-ciudadano-b", "Ciudadano empresa B", RolUsuario.CIUDADANO, EmpresaPrueba.B),
    CHOFER("chofer", "dev-chofer", "Chofer empresa A", RolUsuario.CHOFER, EmpresaPrueba.A);

    private final String clave;
    private final String uid;
    private final String nombre;
    private final RolUsuario rol;
    private final EmpresaPrueba empresa;

    PerfilPrueba(String clave, String uid, String nombre, RolUsuario rol, EmpresaPrueba empresa) {
        this.clave = clave;
        this.uid = uid;
        this.nombre = nombre;
        this.rol = rol;
        this.empresa = empresa;
    }

    public static PerfilPrueba de(String clave) {
        if (clave == null) {
            return null;
        }
        for (PerfilPrueba perfil : values()) {
            if (perfil.clave.equals(clave)) {
                return perfil;
            }
        }
        return null;
    }

    public String getClave() {
        return clave;
    }

    public String getUid() {
        return uid;
    }

    public String getNombre() {
        return nombre;
    }

    public RolUsuario getRol() {
        return rol;
    }

    public EmpresaPrueba getEmpresa() {
        return empresa;
    }

    public enum EmpresaPrueba {
        NINGUNA,
        A,
        B
    }
}
