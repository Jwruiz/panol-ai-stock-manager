package com.panol.demo.controller;

import com.panol.demo.service.PanolService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatWebController {

    private final PanolService panolService;

    @PostMapping
    public Map<String, String> enviarMensaje(@RequestBody Map<String, String> payload) {
        String mensaje = payload.getOrDefault("mensaje", "");
        String respuesta = panolService.procesarMensajeWhatsApp(mensaje);
        return Map.of("respuesta", respuesta);
    }
}
