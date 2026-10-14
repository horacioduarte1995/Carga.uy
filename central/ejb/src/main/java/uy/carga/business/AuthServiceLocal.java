package uy.carga.business;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.business.exception.NegocioException;
import uy.carga.domain.Empresa;
import uy.carga.domain.PerfilCiudadano;
import uy.carga.domain.RolUsuario;

@Local
public interface AuthServiceLocal {

    PerfilCiudadano buscarPorUid(String uid);

    PerfilCiudadano alta(String uid, String nombre, String email, String cedula);

    PerfilCiudadano vincular(Long perfilId, Long empresaId, RolUsuario rol) throws NegocioException;

    void registrarEvento(String identificador, String resultado, String detalle);

    List<Empresa> listarEmpresas();
}
