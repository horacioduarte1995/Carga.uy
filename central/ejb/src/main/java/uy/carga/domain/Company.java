package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "company")
public class Company implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Razón social. */
    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 30, unique = true)
    private String rut;

    /** Nro. de empresa en el registro de transportistas. */
    @Column(name = "registration_number", length = 50)
    private String registrationNumber;

    // Perfil de la empresa de la letra. Opcionales: las empresas del seed no los tienen
    @Column(name = "public_name", length = 200)
    private String publicName;

    @Column(length = 300)
    private String address;
}
