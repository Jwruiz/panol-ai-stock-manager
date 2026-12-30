package com.panol.demo.controller;

import com.panol.demo.dto.HerramientaDtos.AsignacionRequest;
import com.panol.demo.dto.HerramientaDtos.CrearHerramientaRequest;
import com.panol.demo.dto.HerramientaDtos.DevolucionRequest;
import com.panol.demo.dto.HerramientaDtos.HerramientaResponse;
import com.panol.demo.dto.HerramientaDtos.MovimientoResponse;
import com.panol.demo.service.HerramientaService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/herramientas")
public class HerramientaController {

    private final HerramientaService herramientaService;

    public HerramientaController(HerramientaService herramientaService) {
        this.herramientaService = herramientaService;
    }

    @PostMapping
    public ResponseEntity<HerramientaResponse> registrarHerramienta(
            @RequestBody CrearHerramientaRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(herramientaService.registrarHerramienta(request, idempotencyKey));
    }

    @GetMapping
    public ResponseEntity<List<HerramientaResponse>> listarHerramientas() {
        return ResponseEntity.ok(herramientaService.listarHerramientas());
    }

    @GetMapping("/{herramientaId}")
    public ResponseEntity<HerramientaResponse> obtenerHerramienta(@PathVariable Long herramientaId) {
        return ResponseEntity.ok(herramientaService.obtenerHerramienta(herramientaId));
    }

    @GetMapping("/{herramientaId}/historial")
    public ResponseEntity<List<MovimientoResponse>> obtenerHistorial(@PathVariable Long herramientaId) {
        return ResponseEntity.ok(herramientaService.obtenerHistorial(herramientaId));
    }

    @PostMapping("/{herramientaId}/asignaciones")
    public ResponseEntity<MovimientoResponse> asignar(
            @PathVariable Long herramientaId,
            @RequestBody AsignacionRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(herramientaService.asignar(herramientaId, request, idempotencyKey));
    }

    @PostMapping("/{herramientaId}/devoluciones")
    public ResponseEntity<MovimientoResponse> devolver(
            @PathVariable Long herramientaId,
            @RequestBody DevolucionRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(herramientaService.devolver(herramientaId, request, idempotencyKey));
    }
}
