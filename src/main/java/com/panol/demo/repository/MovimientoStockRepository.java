package com.panol.demo.repository;

import com.panol.demo.model.MovimientoStock;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MovimientoStockRepository extends JpaRepository<MovimientoStock, Long> {

    boolean existsByIdempotencyKey(String idempotencyKey);
}



