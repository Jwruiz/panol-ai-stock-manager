package com.panol.demo.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "productos")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String nombre;

    private String unidad;

    @Column(nullable = false)
    private Integer stockActual;

    @PrePersist
    @PreUpdate
    public void normalizarNombre() {
        if (this.nombre != null) {
            this.nombre = this.nombre.toLowerCase().trim();
        }
    }
}
