package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.io.Serializable;

/**
 * Parámetros de fiscalización guardados en base, para cambiarlos sin redeploy.
 * Hay una sola fila, con {@link #ID}. El plazo en días no está fijo en el código:
 * lo carga el seed de desarrollo.
 */
@Entity
@Table(name = "inspection_parameter")
public class InspectionParameter implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final long ID = 1L;

    @Id
    private Long id;

    @Column(name = "defense_deadline_days", nullable = false)
    private int defenseDeadlineDays;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public int getDefenseDeadlineDays() {
        return defenseDeadlineDays;
    }

    public void setDefenseDeadlineDays(int defenseDeadlineDays) {
        this.defenseDeadlineDays = defenseDeadlineDays;
    }
}
