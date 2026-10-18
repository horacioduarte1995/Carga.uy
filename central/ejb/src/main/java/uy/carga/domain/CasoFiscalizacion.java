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
import jakarta.persistence.Version;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * Núcleo provisorio del caso. CUC-02 puede reemplazar esta clase.
 * No detecta ni notifica: solo guarda los datos que CUC-03 necesita leer.
 * La fecha de notificación no se lee por el getter: el único acceso es {@link FechaNotificacionCaso}.
 */
@Entity
@Table(name = "caso_fiscalizacion")
public class CasoFiscalizacion implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private TipoIncumplimiento tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private EstadoCasoFiscalizacion estado;

    @Version
    private Long version;

    @ManyToOne(optional = false)
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    @ManyToOne(optional = false)
    @JoinColumn(name = "vehiculo_id", nullable = false)
    private Vehiculo vehiculo;

    @Column(name = "fecha_notificacion")
    private LocalDate fechaNotificacion;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public TipoIncumplimiento getTipo() {
        return tipo;
    }

    public void setTipo(TipoIncumplimiento tipo) {
        this.tipo = tipo;
    }

    public EstadoCasoFiscalizacion getEstado() {
        return estado;
    }

    public void setEstado(EstadoCasoFiscalizacion estado) {
        this.estado = estado;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public Empresa getEmpresa() {
        return empresa;
    }

    public void setEmpresa(Empresa empresa) {
        this.empresa = empresa;
    }

    public Vehiculo getVehiculo() {
        return vehiculo;
    }

    public void setVehiculo(Vehiculo vehiculo) {
        this.vehiculo = vehiculo;
    }

    public void setFechaNotificacion(LocalDate fechaNotificacion) {
        this.fechaNotificacion = fechaNotificacion;
    }

    LocalDate getFechaNotificacion() {
        return fechaNotificacion;
    }
}
