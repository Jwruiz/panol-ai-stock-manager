package com.panol.demo.repository;

import com.panol.demo.model.Producto;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ProductoRepository extends JpaRepository<Producto, Long> {
    Optional<Producto> findByNombreContainingIgnoreCase(String nombre);
}
