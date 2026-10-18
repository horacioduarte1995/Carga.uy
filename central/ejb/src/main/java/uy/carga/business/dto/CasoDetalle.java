package uy.carga.business.dto;

import java.time.LocalDate;
import uy.carga.domain.EstadoCasoFiscalizacion;
import uy.carga.domain.TipoIncumplimiento;

/**
 * Caso, descargo y versión. La evidencia por tipo todavía no está modelada.
 */
public class CasoDetalle {

    private final Long id;
    private final TipoIncumplimiento tipo;
    private final EstadoCasoFiscalizacion estado;
    private final Long version;
    private final Long empresaId;
    private final Long vehiculoId;
    private final LocalDate fechaNotificacion;
    private final String descargo;

    public CasoDetalle(
            Long id,
            TipoIncumplimiento tipo,
            EstadoCasoFiscalizacion estado,
            Long version,
            Long empresaId,
            Long vehiculoId,
            LocalDate fechaNotificacion,
            String descargo) {
        this.id = id;
        this.tipo = tipo;
        this.estado = estado;
        this.version = version;
        this.empresaId = empresaId;
        this.vehiculoId = vehiculoId;
        this.fechaNotificacion = fechaNotificacion;
        this.descargo = descargo;
    }

    public Long getId() {
        return id;
    }

    public TipoIncumplimiento getTipo() {
        return tipo;
    }

    public EstadoCasoFiscalizacion getEstado() {
        return estado;
    }

    public Long getVersion() {
        return version;
    }

    public Long getEmpresaId() {
        return empresaId;
    }

    public Long getVehiculoId() {
        return vehiculoId;
    }

    public LocalDate getFechaNotificacion() {
        return fechaNotificacion;
    }

    public String getDescargo() {
        return descargo;
    }
}
