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

/**
 * Localidad del catálogo precargado (db/localities.json). El origen y el destino de una Guía se
 * eligen de acá, y sus coordenadas son las que usa la regla de desvío de ruta (CUC-02). Son las
 * del centro de cada ciudad, aproximadas.
 */
@Getter
@Setter
@Entity
@Table(name = "locality")
public class Locality implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100, unique = true)
    private String name;

    @Column(nullable = false, length = 100)
    private String department;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;
}
