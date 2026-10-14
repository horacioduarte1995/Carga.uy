package uy.carga.mock;

import java.io.Serializable;
import uy.carga.domain.Empresa;
import uy.carga.domain.PerfilCiudadano;
import uy.carga.domain.RolUsuario;

/**
 * Usuario autenticado en la sesion HTTP. La identidad viene de gub.uy.
 */
public class UsuarioSesion implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String SESSION_KEY = "usuarioSesion";

    private final Long perfilId;
    private final String uid;
    private final String nombre;
    private final String email;
    private final String cedula;
    private final String rol;
    private final Long empresaId;
    private final String empresaNombre;

    public UsuarioSesion(
            Long perfilId,
            String uid,
            String nombre,
            String email,
            String cedula,
            String rol,
            Long empresaId,
            String empresaNombre) {
        this.perfilId = perfilId;
        this.uid = uid;
        this.nombre = nombre;
        this.email = email;
        this.cedula = cedula;
        this.rol = rol;
        this.empresaId = empresaId;
        this.empresaNombre = empresaNombre;
    }

    public static UsuarioSesion desde(PerfilCiudadano perfil) {
        Empresa empresa = perfil.getEmpresa();
        RolUsuario rol = perfil.getRol();
        return new UsuarioSesion(
                perfil.getId(),
                perfil.getUid(),
                perfil.getNombre(),
                perfil.getEmail(),
                perfil.getCedula(),
                rol == null ? null : rol.name(),
                empresa == null ? null : empresa.getId(),
                empresa == null ? null : empresa.getNombre());
    }

    public String getHome() {
        if (empresaId == null || rol == null) {
            return "/perfil/empresa";
        }
        if ("CHOFER".equals(rol)) {
            return "/chofer";
        }
        if ("FUNCIONARIO".equals(rol)) {
            return "/funcionario";
        }
        return "/viajes";
    }

    public Long getPerfilId() {
        return perfilId;
    }

    public String getUid() {
        return uid;
    }

    public String getNombre() {
        return nombre;
    }

    public String getEmail() {
        return email;
    }

    public String getCedula() {
        return cedula;
    }

    public String getRol() {
        return rol;
    }

    public Long getEmpresaId() {
        return empresaId;
    }

    public String getEmpresaNombre() {
        return empresaNombre;
    }
}
