package com.panol.demo.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleIllegalArgumentException(IllegalArgumentException ex) {
        String detalle = (ex.getMessage() != null && !ex.getMessage().isBlank())
                ? ex.getMessage()
                : "El valor proporcionado es inválido.";
        return ResponseEntity.badRequest().body("⚠️ " + detalle);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<String> handleIllegalStateException(IllegalStateException ex) {
        String detalle = (ex.getMessage() != null && !ex.getMessage().isBlank())
                ? ex.getMessage()
                : "No se pudo completar la operación por el estado actual del stock.";
        return ResponseEntity.status(HttpStatus.CONFLICT).body("⚠️ " + detalle);
    }
}