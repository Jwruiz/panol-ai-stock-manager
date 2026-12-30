package com.panol.demo.dto;

import java.time.LocalDateTime;

public final class HerramientaDtos {

    private HerramientaDtos() {}

    public record CrearHerramientaRequest(
            String codigoControl,
            String descripcion,
            String marca,
            String modelo,
            String ubicacionInicial
    ) {}

    public record AsignacionRequest(
            String servicio,
            String ubicacion,
            String supervisor,
            String observaciones
    ) {}

    public record DevolucionRequest(
            String ubicacion,
            String responsableMovimiento,
            String observaciones
    ) {}

    public record HerramientaResponse(
            Long id,
            String codigoControl,
            String descripcion,
            String marca,
            String modelo,
            String estado,
            String servicioActual,
            String ubicacionActual,
            String supervisorActual,
            LocalDateTime fechaUltimoMovimiento
    ) {}

    public record MovimientoResponse(
            Long id,
            String codigoControl,
            String tipo,
            LocalDateTime fechaMovimiento,
            String servicio,
            String ubicacion,
            String supervisor,
            String responsableMovimiento,
            String observaciones
    ) {}
}
