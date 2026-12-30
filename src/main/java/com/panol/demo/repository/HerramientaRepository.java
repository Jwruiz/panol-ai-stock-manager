package com.panol.demo.repository;

import com.panol.demo.model.Herramienta;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface HerramientaRepository extends JpaRepository<Herramienta, Long> {

    boolean existsByCodigoControlIgnoreCase(String codigoControl);

    List<Herramienta> findAllByOrderByCodigoControlAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM Herramienta h WHERE h.id = :id")
    Optional<Herramienta> findByIdForUpdate(@Param("id") Long id);
}
