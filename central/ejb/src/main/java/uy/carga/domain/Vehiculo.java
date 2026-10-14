package uy.carga.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDate;

@Entity
@Table(name = "vehiculo")
public class Vehiculo implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    @Column(nullable = false, length = 20)
    private String matricula;

    @Column(length = 100)
    private String configuracion;

    @Column(name = "pnc_numero", length = 50)
    private String pncNumero;

    @Column(name = "pnc_vigente_hasta")
    private LocalDate pncVigenteHasta;

    @Column(name = "itv_vigente_hasta")
    private LocalDate itvVigenteHasta;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Empresa getEmpresa() {
        return empresa;
    }

    public void setEmpresa(Empresa empresa) {
        this.empresa = empresa;
    }

    public String getMatricula() {
        return matricula;
    }

    public void setMatricula(String matricula) {
        this.matricula = matricula;
    }

    public String getConfiguracion() {
        return configuracion;
    }

    public void setConfiguracion(String configuracion) {
        this.configuracion = configuracion;
    }

    public String getPncNumero() {
        return pncNumero;
    }

    public void setPncNumero(String pncNumero) {
        this.pncNumero = pncNumero;
    }

    public LocalDate getPncVigenteHasta() {
        return pncVigenteHasta;
    }

    public void setPncVigenteHasta(LocalDate pncVigenteHasta) {
        this.pncVigenteHasta = pncVigenteHasta;
    }

    public LocalDate getItvVigenteHasta() {
        return itvVigenteHasta;
    }

    public void setItvVigenteHasta(LocalDate itvVigenteHasta) {
        this.itvVigenteHasta = itvVigenteHasta;
    }

    public boolean habilitadoParaFecha(LocalDate fechaViaje) {
        if (fechaViaje == null || pncVigenteHasta == null || itvVigenteHasta == null) {
            return false;
        }
        return !pncVigenteHasta.isBefore(fechaViaje) && !itvVigenteHasta.isBefore(fechaViaje);
    }
}
