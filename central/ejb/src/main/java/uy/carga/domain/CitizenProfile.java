package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "citizen_profile")
public class CitizenProfile implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Column(nullable = false, unique = true, length = 120)
    private String uid;

    @Column(length = 200)
    private String name;

    @Column(length = 200)
    private String email;

    @Column(name = "national_id", length = 20)
    private String nationalId;

    /** La completa la DNIC. Null mientras la PDI no respondió. */
    private LocalDate birthDate;

    @Column(length = 1)
    private String sex;

    @Column(length = 3)
    private String nationality;

    @Column(name = "birth_place", length = 80)
    private String birthPlace;

    @Column(name = "pdi_notice", length = 300)
    private String pdiNotice;

    /**
     * Quedó el login hecho y falta la DNIC. El reintento lo completa.
     * Boolean y no boolean: filas viejas tienen NULL y Hibernate no puede
     * meter null en un primitivo. Null es lo mismo que false.
     */
    @Column(name = "pdi_pending")
    @Getter(AccessLevel.NONE)
    private Boolean pdiPending;

    public boolean isPdiPending() {
        return Boolean.TRUE.equals(pdiPending);
    }

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private UserRole role;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "company_id")
    private Company company;
}
