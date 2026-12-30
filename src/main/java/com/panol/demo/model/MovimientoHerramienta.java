package com.panol.demo.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "movimientos_herramienta")
@Getter
@Setter
@NoArgsConstructor
public class MovimientoHerramienta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "herramienta_id", nullable = false)
    private Herramienta herramienta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private TipoMovimientoHerramienta tipo;

    @Column(nullable = false)
    private LocalDateTime fechaMovimiento;

    @Column(length = 160)
    private String servicio;

    @Column(length = 160)
    private String ubicacion;

    @Column(length = 120)
    private String supervisor;

    @Column(name = "responsable_movimiento", length = 120)
    private String responsableMovimiento;

    @Column(length = 500)
    private String observaciones;

    @Column(nullable = false, unique = true, length = 128)
    private String idempotencyKey;

    @PrePersist
    public void asignarFechaMovimiento() {
        if (fechaMovimiento == null) {
            fechaMovimiento = LocalDateTime.now();
        }
    }
}
