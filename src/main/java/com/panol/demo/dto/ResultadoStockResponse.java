package com.panol.demo.dto;

public record ResultadoStockResponse(
        String respuesta,
        String idempotencyKey,
        boolean duplicado
) {
    public static ResultadoStockResponse procesado(String idempotencyKey, String respuesta) {
        return new ResultadoStockResponse(respuesta, idempotencyKey, false);
    }

    public static ResultadoStockResponse duplicado(String idempotencyKey, String respuesta) {
        return new ResultadoStockResponse(respuesta, idempotencyKey, true);
    }
}