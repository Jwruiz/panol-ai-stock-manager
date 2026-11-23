package com.panol.demo.dto;

import java.util.List;

public record SolicitudStockDTO(
        String tipoOperacion, // "ENTRADA" o "SALIDA"
        String destino,       // Ej: "Cuadrilla de Pedro" o "Depósito"
        List<ItemMovimientoDTO> items
) {}
