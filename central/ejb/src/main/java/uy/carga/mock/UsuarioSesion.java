package uy.carga.mock;

import java.io.Serializable;

/**
 * Sesion mock del ciudadano autenticado (gub.uy se integra despues).
 */
public class UsuarioSesion implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String SESSION_KEY = "usuarioSesion";

    private final String nombre;
    private final String cedula;
    private final Long empresaId;
    private final String empresaNombre;

    public UsuarioSesion(String nombre, String cedula, Long empresaId, String empresaNombre) {
        this.nombre = nombre;
        this.cedula = cedula;
        this.empresaId = empresaId;
        this.empresaNombre = empresaNombre;
    }

    public String getNombre() {
        return nombre;
    }

    public String getCedula() {
        return cedula;
    }

    public Long getEmpresaId() {
        return empresaId;
    }

    public String getEmpresaNombre() {
        return empresaNombre;
    }
}
