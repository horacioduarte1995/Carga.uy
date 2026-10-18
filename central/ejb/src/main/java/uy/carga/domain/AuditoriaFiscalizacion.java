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
import org.hibernate.annotations.Immutable;

/**
 * Pista de solo agregado. Hibernate no la actualiza ({@code @Immutable}) y el trigger de la base
 * rechaza UPDATE y DELETE de la aplicación. Un superusuario de la base puede saltear el trigger.
 */
@Entity
@Immutable
@Table(name = "auditoria_fiscalizacion")
public class AuditoriaFiscalizacion implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "caso_id", nullable = false)
    private CasoFiscalizacion caso;

    @Column(nullable = false, length = 120)
    private String usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AccionAuditoria accion;

    @Column(nullable = false, length = TextosFiscalizacion.FUNDAMENTO_MAX)
    private String fundamento;

    @Column(name = "fecha_hora", nullable = false)
    private Instant fechaHora;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_anterior", nullable = false, length = 40)
    private EstadoCasoFiscalizacion estadoAnterior;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_nuevo", nullable = false, length = 40)
    private EstadoCasoFiscalizacion estadoNuevo;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public CasoFiscalizacion getCaso() {
        return caso;
    }

    public void setCaso(CasoFiscalizacion caso) {
        this.caso = caso;
    }

    public String getUsuario() {
        return usuario;
    }

    public void setUsuario(String usuario) {
        this.usuario = usuario;
    }

    public AccionAuditoria getAccion() {
        return accion;
    }

    public void setAccion(AccionAuditoria accion) {
        this.accion = accion;
    }

    public String getFundamento() {
        return fundamento;
    }

    public void setFundamento(String fundamento) {
        this.fundamento = fundamento;
    }

    public Instant getFechaHora() {
        return fechaHora;
    }

    public void setFechaHora(Instant fechaHora) {
        this.fechaHora = fechaHora;
    }

    public EstadoCasoFiscalizacion getEstadoAnterior() {
        return estadoAnterior;
    }

    public void setEstadoAnterior(EstadoCasoFiscalizacion estadoAnterior) {
        this.estadoAnterior = estadoAnterior;
    }

    public EstadoCasoFiscalizacion getEstadoNuevo() {
        return estadoNuevo;
    }

    public void setEstadoNuevo(EstadoCasoFiscalizacion estadoNuevo) {
        this.estadoNuevo = estadoNuevo;
    }
}
