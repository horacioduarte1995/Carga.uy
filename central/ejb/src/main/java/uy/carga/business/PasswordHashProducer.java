package uy.carga.business;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.security.enterprise.identitystore.Pbkdf2PasswordHash;

/**
 * WildFly no registra {@code Pbkdf2PasswordHash} como bean si el despliegue no usa
 * anotaciones de Jakarta Security. La implementación sigue siendo la de Soteria
 * que trae el servidor; acá solo se instancia, con los mismos defaults
 * (PBKDF2WithHmacSHA256, 2048 iteraciones).
 */
@ApplicationScoped
public class PasswordHashProducer {

    static final String IMPLEMENTACION =
            "org.glassfish.soteria.identitystores.hash.Pbkdf2PasswordHashImpl";

    @Produces
    @ApplicationScoped
    public Pbkdf2PasswordHash passwords() {
        try {
            Class<?> type = Class.forName(IMPLEMENTACION);
            return (Pbkdf2PasswordHash) type.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(
                    "No está el hash de contraseñas del contenedor (" + IMPLEMENTACION + ").", ex);
        }
    }
}
