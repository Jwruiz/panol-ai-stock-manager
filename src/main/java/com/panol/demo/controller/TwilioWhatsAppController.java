package com.panol.demo.controller;

import com.panol.demo.service.PanolService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/webhook/twilio")
@RequiredArgsConstructor
public class TwilioWhatsAppController {

    private final PanolService panolService;

    @PostMapping(produces = MediaType.APPLICATION_XML_VALUE)
    public String recibirMensajeWhatsApp(
            @RequestParam("Body") String mensajeEntrante,
            @RequestParam("From") String remitente) {

        String respuestaBot = panolService.procesarMensajeWhatsApp(mensajeEntrante);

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
}
