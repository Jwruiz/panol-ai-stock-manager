package com.panol.demo.dto;

import java.util.List;

public record MovimientoStockCommand(
        TipoOperacionConfirmada tipoOperacion,
        String responsable,
        String comprobante,
        String destino,
        List<LineaMovimientoConfirmada> lineas
) {

    public enum TipoOperacionConfirmada {
        ENTRADA,
        SALIDA
    }

    public record LineaMovimientoConfirmada(
            Long productoId,
            Integer cantidad,
            String unidad
    ) {}
}