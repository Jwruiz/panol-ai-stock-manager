package com.panol.demo.controller;

import com.panol.demo.service.PanolService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/webhook/whatsapp")
public class WhatsAppWebhookController {

    private final PanolService panolService;

    public WhatsAppWebhookController(PanolService panolService) {
        this.panolService = panolService;
    }

    @PostMapping
    public ResponseEntity<String> recibirMensaje(@RequestBody Map<String, String> payload) {
        String mensaje = payload.get("mensaje");
        String respuestaBot = panolService.procesarMensajeWhatsApp(mensaje);
        return ResponseEntity.ok(respuestaBot);
    }
}
