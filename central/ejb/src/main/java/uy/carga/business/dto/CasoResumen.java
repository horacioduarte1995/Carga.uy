package uy.carga.business.dto;

import java.time.LocalDate;
import uy.carga.domain.EstadoCasoFiscalizacion;
import uy.carga.domain.TipoIncumplimiento;

public class CasoResumen {

    private final Long id;
    private final TipoIncumplimiento tipo;
    private final EstadoCasoFiscalizacion estado;
    private final Long version;
    private final Long empresaId;
    private final Long vehiculoId;
    private final LocalDate fechaNotificacion;

    public CasoResumen(
            Long id,
            TipoIncumplimiento tipo,
            EstadoCasoFiscalizacion estado,
            Long version,
            Long empresaId,
            Long vehiculoId,
            LocalDate fechaNotificacion) {
        this.id = id;
        this.tipo = tipo;
        this.estado = estado;
        this.version = version;
        this.empresaId = empresaId;
        this.vehiculoId = vehiculoId;
        this.fechaNotificacion = fechaNotificacion;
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
}
