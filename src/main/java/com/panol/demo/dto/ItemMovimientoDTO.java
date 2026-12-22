package com.panol.demo.dto;

public record ItemMovimientoDTO(
        String producto,
        String especificacion, // ej: marca, medida o modelo si viene en el texto; null si no está
        Integer cantidad,      // null si no viene explícita
        String unidad          // null si no se especifica
) {}