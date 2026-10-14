package uy.carga.business.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

public class CrearGuiaRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long rubroId;
    private Long tipoCargaId;
    private BigDecimal volumen;
    private LocalDate fechaViaje;
    private String origen;
    private String destino;

    public Long getRubroId() {
        return rubroId;
    }

    public void setRubroId(Long rubroId) {
        this.rubroId = rubroId;
    }

    public Long getTipoCargaId() {
        return tipoCargaId;
    }

    public void setTipoCargaId(Long tipoCargaId) {
        this.tipoCargaId = tipoCargaId;
    }

    public BigDecimal getVolumen() {
        return volumen;
    }

    public void setVolumen(BigDecimal volumen) {
        this.volumen = volumen;
    }

    public LocalDate getFechaViaje() {
        return fechaViaje;
    }

    public void setFechaViaje(LocalDate fechaViaje) {
        this.fechaViaje = fechaViaje;
    }

    public String getOrigen() {
        return origen;
    }

    public void setOrigen(String origen) {
        this.origen = origen;
    }

    public String getDestino() {
        return destino;
    }

    public void setDestino(String destino) {
        this.destino = destino;
    }
}
