package com.panol.demo.service;

import com.panol.demo.dto.HerramientaDtos.AsignacionRequest;
import com.panol.demo.dto.HerramientaDtos.CrearHerramientaRequest;
import com.panol.demo.dto.HerramientaDtos.DevolucionRequest;
import com.panol.demo.model.Herramienta;
import com.panol.demo.model.MovimientoHerramienta;
import com.panol.demo.model.TipoMovimientoHerramienta;
import com.panol.demo.repository.HerramientaRepository;
import com.panol.demo.repository.MovimientoHerramientaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HerramientaServiceTest {

    @Mock
    private HerramientaRepository herramientaRepository;

    @Mock
    private MovimientoHerramientaRepository movimientoRepository;

    @Mock
    private PlatformTransactionManager transactionManager;

    private HerramientaService service;

    @BeforeEach
    void setUp() {
        lenient().when(transactionManager.getTransaction(any()))
                .thenAnswer(invocation -> new SimpleTransactionStatus());
        service = new HerramientaService(herramientaRepository, movimientoRepository, transactionManager);
    }

    @Test
    void registrarHerramienta_creaActivoYEventoDeAltaConUbicacionInicial() {
        when(movimientoRepository.findByIdempotencyKey("alta-1")).thenReturn(Optional.empty());
        when(herramientaRepository.existsByCodigoControlIgnoreCase("INT-0007")).thenReturn(false);
        when(herramientaRepository.save(any())).thenAnswer(invocation -> {
            Herramienta herramienta = invocation.getArgument(0);
            herramienta.setId(7L);
            return herramienta;
        });
        when(movimientoRepository.save(any())).thenAnswer(invocation -> {
            MovimientoHerramienta movimiento = invocation.getArgument(0);
            movimiento.setId(11L);
            movimiento.setFechaMovimiento(LocalDateTime.of(2026, 12, 30, 12, 0));
            return movimiento;
        });

        var response = service.registrarHerramienta(
                new CrearHerramientaRequest(" int-0007 ", "Martillo demoledor", "Acme", "MX-9", "Pañol"),
                "alta-1"
        );

        assertEquals(7L, response.id());
        assertEquals("INT-0007", response.codigoControl());
        assertEquals("Acme", response.marca());
        assertEquals("MX-9", response.modelo());
        assertEquals("DISPONIBLE", response.estado());
        assertEquals("Pañol", response.ubicacionActual());
        verify(movimientoRepository).save(any(MovimientoHerramienta.class));
    }

    @Test
    void asignar_registraServicioUbicacionYSupervisorEnHistorial() {
        Herramienta herramienta = herramienta(7L);
        when(movimientoRepository.findByIdempotencyKey("asig-1")).thenReturn(Optional.empty());
        when(herramientaRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(herramienta));
        when(movimientoRepository.findFirstByHerramientaIdOrderByFechaMovimientoDescIdDesc(7L))
                .thenReturn(Optional.of(movimiento(11L, herramienta, TipoMovimientoHerramienta.ALTA, null)));
        when(movimientoRepository.save(any())).thenAnswer(invocation -> {
            MovimientoHerramienta movimiento = invocation.getArgument(0);
            movimiento.setId(12L);
            movimiento.setFechaMovimiento(LocalDateTime.of(2026, 12, 30, 12, 30));
            return movimiento;
        });

        var response = service.asignar(
                7L,
                new AsignacionRequest("Servicio Norte", "Edificio A", "Lucía Díaz", null),
                "asig-1"
        );

        assertEquals("ASIGNACION", response.tipo());
        assertEquals("Servicio Norte", response.servicio());
        assertEquals("Edificio A", response.ubicacion());
        assertEquals("Lucía Díaz", response.supervisor());
    }

    @Test
    void asignar_activoAsignadoRegistraReasignacionSinPerderHistorial() {
        Herramienta herramienta = herramienta(7L);
        when(movimientoRepository.findByIdempotencyKey("asig-2")).thenReturn(Optional.empty());
        when(herramientaRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(herramienta));
        when(movimientoRepository.findFirstByHerramientaIdOrderByFechaMovimientoDescIdDesc(7L))
                .thenReturn(Optional.of(movimiento(
                        12L, herramienta, TipoMovimientoHerramienta.ASIGNACION, "Servicio anterior"
                )));
        when(movimientoRepository.save(any())).thenAnswer(invocation -> {
            MovimientoHerramienta movimiento = invocation.getArgument(0);
            movimiento.setId(13L);
            movimiento.setFechaMovimiento(LocalDateTime.of(2026, 12, 30, 13, 0));
            return movimiento;
        });

        var response = service.asignar(
                7L,
                new AsignacionRequest("Servicio nuevo", "Edificio B", "Mario Solís", "Cambio de cuadrilla"),
                "asig-2"
        );

        assertEquals("REASIGNACION", response.tipo());
        assertEquals("Servicio nuevo", response.servicio());
        assertEquals("Mario Solís", response.supervisor());
    }

    @Test
    void asignar_conReintentoIdempotenteNoAgregaUnSegundoEvento() {
        Herramienta herramienta = herramienta(7L);
        MovimientoHerramienta existing = movimiento(
                12L, herramienta, TipoMovimientoHerramienta.ASIGNACION, "Servicio Norte"
        );
        existing.setUbicacion("Edificio A");
        existing.setSupervisor("Lucía Díaz");
        existing.setObservaciones(null);
        existing.setIdempotencyKey("asig-1");
        when(movimientoRepository.findByIdempotencyKey("asig-1")).thenReturn(Optional.of(existing));

        var response = service.asignar(
                7L,
                new AsignacionRequest("Servicio Norte", "Edificio A", "Lucía Díaz", null),
                "asig-1"
        );

        assertEquals(12L, response.id());
        verify(herramientaRepository, never()).findByIdForUpdate(any());
        verify(movimientoRepository, never()).save(any());
    }

    @Test
    void devolver_activoDisponibleDevuelveConflicto() {
        Herramienta herramienta = herramienta(7L);
        when(movimientoRepository.findByIdempotencyKey("dev-1")).thenReturn(Optional.empty());
        when(herramientaRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(herramienta));
        when(movimientoRepository.findFirstByHerramientaIdOrderByFechaMovimientoDescIdDesc(7L))
                .thenReturn(Optional.of(movimiento(11L, herramienta, TipoMovimientoHerramienta.ALTA, null)));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.devolver(
                        7L,
                        new DevolucionRequest("Pañol central", "Lucía Díaz", null),
                        "dev-1"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(movimientoRepository, never()).save(any());
    }

    @Test
    void devolver_asignadoRegistraEventoDevolucionConUbicacion() {
        Herramienta herramienta = herramienta(7L);
        when(movimientoRepository.findByIdempotencyKey("dev-1")).thenReturn(Optional.empty());
        when(herramientaRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(herramienta));
        when(movimientoRepository.findFirstByHerramientaIdOrderByFechaMovimientoDescIdDesc(7L))
                .thenReturn(Optional.of(movimiento(
                        12L, herramienta, TipoMovimientoHerramienta.ASIGNACION, "Servicio Norte"
                )));
        when(movimientoRepository.save(any())).thenAnswer(invocation -> {
            MovimientoHerramienta movimiento = invocation.getArgument(0);
            movimiento.setId(13L);
            movimiento.setFechaMovimiento(LocalDateTime.of(2026, 12, 30, 14, 0));
            return movimiento;
        });

        var response = service.devolver(
                7L,
                new DevolucionRequest("Pañol central", "Lucía Díaz", "Fin de servicio"),
                "dev-1"
        );

        assertEquals("DEVOLUCION", response.tipo());
        assertEquals("Pañol central", response.ubicacion());
        assertEquals("Lucía Díaz", response.responsableMovimiento());
        assertEquals("Fin de servicio", response.observaciones());
    }

    private Herramienta herramienta(Long id) {
        Herramienta herramienta = new Herramienta();
        herramienta.setId(id);
        herramienta.setCodigoControl("INT-0007");
        herramienta.setDescripcion("Martillo demoledor");
        herramienta.setMarca("Acme");
        herramienta.setModelo("MX-9");
        return herramienta;
    }

    private MovimientoHerramienta movimiento(
            Long id,
            Herramienta herramienta,
            TipoMovimientoHerramienta tipo,
            String servicio) {
        MovimientoHerramienta movimiento = new MovimientoHerramienta();
        movimiento.setId(id);
        movimiento.setHerramienta(herramienta);
        movimiento.setTipo(tipo);
        movimiento.setFechaMovimiento(LocalDateTime.of(2026, 12, 30, 12, 0));
        movimiento.setServicio(servicio);
        return movimiento;
    }
}
