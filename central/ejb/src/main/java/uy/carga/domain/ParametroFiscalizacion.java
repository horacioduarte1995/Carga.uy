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
@Table(name = "parametro_fiscalizacion")
public class ParametroFiscalizacion implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final long ID = 1L;

    @Id
    private Long id;

    @Column(name = "plazo_descargo_dias", nullable = false)
    private int plazoDescargoDias;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public int getPlazoDescargoDias() {
        return plazoDescargoDias;
    }

    public void setPlazoDescargoDias(int plazoDescargoDias) {
        this.plazoDescargoDias = plazoDescargoDias;
    }
}
