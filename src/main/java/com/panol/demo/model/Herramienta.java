package com.panol.demo.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "herramientas")
@Getter
@Setter
@NoArgsConstructor
public class Herramienta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo_control", nullable = false, unique = true, length = 64)
    private String codigoControl;

    @Column(nullable = false, length = 160)
    private String descripcion;

    @Column(nullable = false, length = 120)
    private String marca;

    @Column(nullable = false, length = 120)
    private String modelo;
}
