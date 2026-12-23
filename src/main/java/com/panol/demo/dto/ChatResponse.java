package com.panol.demo.dto;

public record ChatResponse(
        String respuesta,
        String idempotencyKey,
        boolean duplicado
) {
    public static ChatResponse deRespuesta(String respuesta) {
        return new ChatResponse(respuesta, null, false);
    }
}