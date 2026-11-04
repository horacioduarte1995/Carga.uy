package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/**
 * Rol que se le dio a una cédula que todavía no entró nunca con gub.uy (RF-07). El perfil del
 * ciudadano recién se crea en su primer ingreso; ahí se le aplica esta asignación y se borra.
 *
 * El funcionario asocia ciudadanos y choferes a una empresa; el administrador da el rol de
 * funcionario, sin empresa. Una cédula tiene a lo sumo una asignación pendiente.
 */
@Getter
@Setter
@Entity
@Table(name = "user_assignment")
public class UserAssignment implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "national_id", nullable = false, length = 20, unique = true)
    private String nationalId;

    @Column(length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role;

    /** Vacía para un funcionario. */
    @ManyToOne
    @JoinColumn(name = "company_id")
    private Company company;

    @Column(name = "created_by", nullable = false, length = 100)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
