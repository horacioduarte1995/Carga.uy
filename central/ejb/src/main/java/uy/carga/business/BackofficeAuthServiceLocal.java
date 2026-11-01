package uy.carga.business;

import jakarta.ejb.Local;
import uy.carga.business.exception.UnauthorizedException;
import uy.carga.mock.SessionUser;

@Local
public interface BackofficeAuthServiceLocal {

    /**
     * Valida usuario y contraseña del backoffice. No toca la sesión HTTP.
     * Si no corresponde, el mensaje es siempre {@code Credenciales inválidas}.
     */
    SessionUser autenticar(String username, String password) throws UnauthorizedException;
}
