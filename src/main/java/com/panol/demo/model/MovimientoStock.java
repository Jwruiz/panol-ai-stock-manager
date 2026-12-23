package com.panol.demo.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "movimientos_stock")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MovimientoStock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoMovimiento tipo;

    @Column(nullable = false)
    private Integer cantidad;

    private String destino;

    private LocalDateTime fecha;

    private String responsable; // ej: operario que retira o entrega

    private String comprobante; // ej: remito, vale, orden o referencia

    @Column(name = "idempotency_key", unique = true, length = 128)
    private String idempotencyKey;

    @PrePersist
    public void asignarFecha() {
        if (this.fecha == null) {
            this.fecha = LocalDateTime.now();
        }
    }
}
