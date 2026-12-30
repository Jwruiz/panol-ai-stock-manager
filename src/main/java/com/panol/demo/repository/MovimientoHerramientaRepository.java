package com.panol.demo.repository;

import com.panol.demo.model.MovimientoHerramienta;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MovimientoHerramientaRepository extends JpaRepository<MovimientoHerramienta, Long> {

    @EntityGraph(attributePaths = "herramienta")
    Optional<MovimientoHerramienta> findByIdempotencyKey(String idempotencyKey);

    @EntityGraph(attributePaths = "herramienta")
    Optional<MovimientoHerramienta> findFirstByHerramientaIdOrderByFechaMovimientoDescIdDesc(Long herramientaId);

    @EntityGraph(attributePaths = "herramienta")
    List<MovimientoHerramienta> findAllByHerramientaIdOrderByFechaMovimientoDescIdDesc(Long herramientaId);
}
