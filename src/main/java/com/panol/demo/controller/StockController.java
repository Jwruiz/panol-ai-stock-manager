package com.panol.demo.controller;

import com.panol.demo.model.Producto;
import com.panol.demo.service.PanolService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/stock")
public class StockController {

    private final PanolService panolService;

    public StockController(PanolService panolService) {
        this.panolService = panolService;
    }

    @GetMapping
    public ResponseEntity<List<Producto>> listarInventario() {
        return ResponseEntity.ok(panolService.obtenerStockActual());
    }
}
