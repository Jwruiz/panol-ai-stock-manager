package com.panol.demo.controller;

import com.panol.demo.dto.ChatRequest;
import com.panol.demo.dto.ChatResponse;
import com.panol.demo.dto.ResultadoStockResponse;
import com.panol.demo.service.PanolService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ChatWebController {

    private final PanolService panolService;

    public ChatWebController(PanolService panolService) {
        this.panolService = panolService;
    }

    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader,
            @RequestBody ChatRequest request) {

        if (request == null || request.mensaje() == null || request.mensaje().isBlank()) {
            return ResponseEntity.badRequest()
                    .body(ChatResponse.deRespuesta("Por favor, escribí un mensaje o consulta."));
        }

        String mensajeLimpio = request.mensaje().trim();
        String effectiveKey = resolverIdempotencyKey(idempotencyKeyHeader, mensajeLimpio);

        ResultadoStockResponse resultado = panolService.procesarMensajeIdempotente(mensajeLimpio, effectiveKey);

        return ResponseEntity.ok(new ChatResponse(
                resultado.respuesta(),
                effectiveKey,
                resultado.duplicado()
        ));
    }

    private String resolverIdempotencyKey(String headerKey, String mensaje) {
        if (headerKey != null && !headerKey.isBlank()) {
            return headerKey.trim();
        }
        // Fallback si se llama sin header (ej. curl o pruebas rápidas): hash del mensaje + ventana de 1 minuto
        long minutoActual = Instant.now().getEpochSecond() / 60;
        return sha256(mensaje.toLowerCase() + ":" + minutoActual);
    }

    private String sha256(String valor) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(valor.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                String h = Integer.toHexString(0xff & b);
                if (h.length() == 1) hex.append('0');
                hex.append(h);
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Error calculando SHA-256", e);
        }
    }
}