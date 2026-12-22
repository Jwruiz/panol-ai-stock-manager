package com.panol.demo.dto;

import java.util.List;

public record SolicitudStockDTO(
        TipoOperacion tipoOperacion,
        String destino,
        String responsable,
        String comprobante,
        boolean ambiguo,
        List<String> faltantes,
        String aclaracionSugerida,
        List<ItemMovimientoDTO> items
) {
    public enum TipoOperacion {
        ENTRADA,
        SALIDA,
        DESCONOCIDO
    }
}