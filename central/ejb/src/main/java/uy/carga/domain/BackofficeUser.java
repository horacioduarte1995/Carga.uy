package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.io.Serializable;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

/**
 * Usuario interno del backoffice (autoridad o administrador). No es un CitizenProfile:
 * no entra por gub.uy y no tiene empresa.
 *
 * La contraseña no se guarda en claro. passwordHash es el texto que devuelve
 * Pbkdf2PasswordHash: algoritmo, iteraciones, salt y hash en el mismo String
 * ({@code algoritmo:iteraciones:base64(salt):base64(hash)}). No hay columnas de salt ni de iteraciones.
 */
@Getter
@Setter
@Entity
@Table(name = "backoffice_user")
public class BackofficeUser implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Column(nullable = false, unique = true, length = 60)
    private String username;

    @Column(name = "full_name", length = 200)
    private String fullName;

    /** Alcanza para el texto completo del hash (con los valores por defecto ronda los 120 caracteres). */
    @Column(name = "password_hash", nullable = false, length = 512)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role;

    @Column(nullable = false)
    private boolean active = true;
}
