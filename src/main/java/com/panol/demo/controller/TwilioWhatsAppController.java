package com.panol.demo.controller;

import com.panol.demo.dto.ResultadoStockResponse;
import com.panol.demo.service.PanolService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/webhook/twilio")
@RequiredArgsConstructor
public class TwilioWhatsAppController {

    private final PanolService panolService;

    @PostMapping(produces = MediaType.APPLICATION_XML_VALUE)
    public String recibirMensajeWhatsApp(
            @RequestParam("Body") String mensajeEntrante,
            @RequestParam("From") String remitente,
            @RequestParam(value = "MessageSid", required = false) String messageSid) {

        String mensajeLimpio = mensajeEntrante != null ? mensajeEntrante.trim() : "";
        String idempotencyKey = resolverIdempotencyKey(messageSid, remitente, mensajeLimpio);

        ResultadoStockResponse resultado = panolService.procesarMensajeIdempotente(mensajeLimpio, idempotencyKey);
        String respuestaBot = resultado.respuesta() != null ? resultado.respuesta() : "";

        String respuestaSegura = respuestaBot
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");

        return """
               <?xml version="1.0" encoding="UTF-8"?>
               <Response>
                   <Message>%s</Message>
               </Response>
               """.formatted(respuestaSegura);
    }

    private String resolverIdempotencyKey(String messageSid, String remitente, String mensaje) {
        if (messageSid != null && !messageSid.isBlank()) {
            return "twilio:" + messageSid.trim();
        }
        long minutoActual = Instant.now().getEpochSecond() / 60;
        String origen = remitente != null ? remitente.trim() : "desconocido";
        return sha256("twilio:" + origen + ":" + mensaje.toLowerCase() + ":" + minutoActual);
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