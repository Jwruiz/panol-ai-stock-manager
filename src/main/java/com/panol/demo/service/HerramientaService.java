package com.panol.demo.service;

import com.panol.demo.dto.HerramientaDtos.AsignacionRequest;
import com.panol.demo.dto.HerramientaDtos.CrearHerramientaRequest;
import com.panol.demo.dto.HerramientaDtos.DevolucionRequest;
import com.panol.demo.dto.HerramientaDtos.HerramientaResponse;
import com.panol.demo.dto.HerramientaDtos.MovimientoResponse;
import com.panol.demo.model.Herramienta;
import com.panol.demo.model.MovimientoHerramienta;
import com.panol.demo.model.TipoMovimientoHerramienta;
import com.panol.demo.repository.HerramientaRepository;
import com.panol.demo.repository.MovimientoHerramientaRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class HerramientaService {

    private final HerramientaRepository herramientaRepository;
    private final MovimientoHerramientaRepository movimientoRepository;
    private final TransactionTemplate transactionTemplate;

    public HerramientaService(
            HerramientaRepository herramientaRepository,
            MovimientoHerramientaRepository movimientoRepository,
            PlatformTransactionManager transactionManager) {
        this.herramientaRepository = herramientaRepository;
        this.movimientoRepository = movimientoRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public HerramientaResponse registrarHerramienta(
            CrearHerramientaRequest request,
            String idempotencyKey) {
        validarAlta(request);
        String key = validarIdempotencyKey(idempotencyKey);

        try {
            return transactionTemplate.execute(status -> {
                var existing = movimientoRepository.findByIdempotencyKey(key);
                if (existing.isPresent()) {
                    return respuestaParaMismaAlta(existing.get(), request, key);
                }
                if (herramientaRepository.existsByCodigoControlIgnoreCase(
                        normalizarCodigo(request.codigoControl()))) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT, "Ya existe una herramienta con ese número de control.");
                }

                Herramienta herramienta = new Herramienta();
                herramienta.setCodigoControl(normalizarCodigo(request.codigoControl()));
                herramienta.setDescripcion(request.descripcion().trim());
                herramienta.setMarca(request.marca().trim());
                herramienta.setModelo(request.modelo().trim());
                herramienta = herramientaRepository.save(herramienta);

                MovimientoHerramienta alta = new MovimientoHerramienta();
                alta.setHerramienta(herramienta);
                alta.setTipo(TipoMovimientoHerramienta.ALTA);
                alta.setUbicacion(request.ubicacionInicial().trim());
                alta.setIdempotencyKey(key);
                movimientoRepository.save(alta);

                return respuestaHerramienta(herramienta, alta);
            });
        } catch (DataIntegrityViolationException ex) {
            var existing = movimientoRepository.findByIdempotencyKey(key);
            if (existing.isPresent()) {
                return respuestaParaMismaAlta(existing.get(), request, key);
            }
            if (herramientaRepository.existsByCodigoControlIgnoreCase(
                    normalizarCodigo(request.codigoControl()))) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "Ya existe una herramienta con ese número de control.", ex);
            }
            throw ex;
        }
    }

    public List<HerramientaResponse> listarHerramientas() {
        return herramientaRepository.findAllByOrderByCodigoControlAsc().stream()
                .map(this::estadoActual)
                .toList();
    }

    public HerramientaResponse obtenerHerramienta(Long herramientaId) {
        Herramienta herramienta = herramientaRepository.findById(herramientaId)
                .orElseThrow(() -> noEncontrada(herramientaId));
        return estadoActual(herramienta);
    }

    public List<MovimientoResponse> obtenerHistorial(Long herramientaId) {
        if (!herramientaRepository.existsById(herramientaId)) {
            throw noEncontrada(herramientaId);
        }
        return movimientoRepository.findAllByHerramientaIdOrderByFechaMovimientoDescIdDesc(herramientaId)
                .stream()
                .map(this::respuestaMovimiento)
                .toList();
    }

    public MovimientoResponse asignar(
            Long herramientaId,
            AsignacionRequest request,
            String idempotencyKey) {
        validarAsignacion(request);
        String key = validarIdempotencyKey(idempotencyKey);

        try {
            return transactionTemplate.execute(status -> {
                var existing = movimientoRepository.findByIdempotencyKey(key);
                if (existing.isPresent()) {
                    return respuestaParaMismaAsignacion(existing.get(), herramientaId, request, key);
                }

                Herramienta herramienta = herramientaRepository.findByIdForUpdate(herramientaId)
                        .orElseThrow(() -> noEncontrada(herramientaId));
                MovimientoHerramienta ultimo = ultimoMovimiento(herramientaId);
                TipoMovimientoHerramienta tipo = estaAsignada(ultimo)
                        ? TipoMovimientoHerramienta.REASIGNACION
                        : TipoMovimientoHerramienta.ASIGNACION;

                MovimientoHerramienta movimiento = new MovimientoHerramienta();
                movimiento.setHerramienta(herramienta);
                movimiento.setTipo(tipo);
                movimiento.setServicio(request.servicio().trim());
                movimiento.setUbicacion(request.ubicacion().trim());
                movimiento.setSupervisor(request.supervisor().trim());
                movimiento.setObservaciones(normalizarOpcional(request.observaciones()));
                movimiento.setIdempotencyKey(key);
                return respuestaMovimiento(movimientoRepository.save(movimiento));
            });
        } catch (DataIntegrityViolationException ex) {
            return movimientoRepository.findByIdempotencyKey(key)
                    .map(movimiento -> respuestaParaMismaAsignacion(movimiento, herramientaId, request, key))
                    .orElseThrow(() -> ex);
        }
    }

    public MovimientoResponse devolver(
            Long herramientaId,
            DevolucionRequest request,
            String idempotencyKey) {
        validarDevolucion(request);
        String key = validarIdempotencyKey(idempotencyKey);

        try {
            return transactionTemplate.execute(status -> {
                var existing = movimientoRepository.findByIdempotencyKey(key);
                if (existing.isPresent()) {
                    return respuestaParaMismaDevolucion(existing.get(), herramientaId, request, key);
                }

                Herramienta herramienta = herramientaRepository.findByIdForUpdate(herramientaId)
                        .orElseThrow(() -> noEncontrada(herramientaId));
                MovimientoHerramienta ultimo = ultimoMovimiento(herramientaId);
                if (!estaAsignada(ultimo)) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT, "La herramienta no tiene una asignación activa para devolver.");
                }

                MovimientoHerramienta movimiento = new MovimientoHerramienta();
                movimiento.setHerramienta(herramienta);
                movimiento.setTipo(TipoMovimientoHerramienta.DEVOLUCION);
                movimiento.setUbicacion(request.ubicacion().trim());
                movimiento.setResponsableMovimiento(normalizarOpcional(request.responsableMovimiento()));
                movimiento.setObservaciones(normalizarOpcional(request.observaciones()));
                movimiento.setIdempotencyKey(key);
                return respuestaMovimiento(movimientoRepository.save(movimiento));
            });
        } catch (DataIntegrityViolationException ex) {
            return movimientoRepository.findByIdempotencyKey(key)
                    .map(movimiento -> respuestaParaMismaDevolucion(movimiento, herramientaId, request, key))
                    .orElseThrow(() -> ex);
        }
    }

    private HerramientaResponse respuestaParaMismaAlta(
            MovimientoHerramienta movimiento,
            CrearHerramientaRequest request,
            String key) {
        Herramienta herramienta = movimiento.getHerramienta();
        boolean mismaSolicitud = movimiento.getTipo() == TipoMovimientoHerramienta.ALTA
                && Objects.equals(movimiento.getIdempotencyKey(), key)
                && herramienta.getCodigoControl().equals(normalizarCodigo(request.codigoControl()))
                && herramienta.getDescripcion().equals(request.descripcion().trim())
                && herramienta.getMarca().equals(request.marca().trim())
                && herramienta.getModelo().equals(request.modelo().trim())
                && Objects.equals(movimiento.getUbicacion(), request.ubicacionInicial().trim());
        if (!mismaSolicitud) {
            throw claveEnUso();
        }
        return estadoActual(herramienta);
    }

    private MovimientoResponse respuestaParaMismaAsignacion(
            MovimientoHerramienta movimiento,
            Long herramientaId,
            AsignacionRequest request,
            String key) {
        boolean mismaSolicitud = (movimiento.getTipo() == TipoMovimientoHerramienta.ASIGNACION
                || movimiento.getTipo() == TipoMovimientoHerramienta.REASIGNACION)
                && Objects.equals(movimiento.getIdempotencyKey(), key)
                && Objects.equals(movimiento.getHerramienta().getId(), herramientaId)
                && Objects.equals(movimiento.getServicio(), request.servicio().trim())
                && Objects.equals(movimiento.getUbicacion(), request.ubicacion().trim())
                && Objects.equals(movimiento.getSupervisor(), request.supervisor().trim())
                && Objects.equals(movimiento.getObservaciones(), normalizarOpcional(request.observaciones()));
        if (!mismaSolicitud) {
            throw claveEnUso();
        }
        return respuestaMovimiento(movimiento);
    }

    private MovimientoResponse respuestaParaMismaDevolucion(
            MovimientoHerramienta movimiento,
            Long herramientaId,
            DevolucionRequest request,
            String key) {
        boolean mismaSolicitud = movimiento.getTipo() == TipoMovimientoHerramienta.DEVOLUCION
                && Objects.equals(movimiento.getIdempotencyKey(), key)
                && Objects.equals(movimiento.getHerramienta().getId(), herramientaId)
                && Objects.equals(movimiento.getUbicacion(), request.ubicacion().trim())
                && Objects.equals(
                        movimiento.getResponsableMovimiento(),
                        normalizarOpcional(request.responsableMovimiento()))
                && Objects.equals(movimiento.getObservaciones(), normalizarOpcional(request.observaciones()));
        if (!mismaSolicitud) {
            throw claveEnUso();
        }
        return respuestaMovimiento(movimiento);
    }

    private HerramientaResponse estadoActual(Herramienta herramienta) {
        MovimientoHerramienta ultimo = ultimoMovimiento(herramienta.getId());
        return respuestaHerramienta(herramienta, ultimo);
    }

    private MovimientoHerramienta ultimoMovimiento(Long herramientaId) {
        return movimientoRepository
                .findFirstByHerramientaIdOrderByFechaMovimientoDescIdDesc(herramientaId)
                .orElse(null);
    }

    private HerramientaResponse respuestaHerramienta(
            Herramienta herramienta,
            MovimientoHerramienta ultimo) {
        boolean asignada = estaAsignada(ultimo);
        return new HerramientaResponse(
                herramienta.getId(),
                herramienta.getCodigoControl(),
                herramienta.getDescripcion(),
                herramienta.getMarca(),
                herramienta.getModelo(),
                asignada ? "ASIGNADA" : "DISPONIBLE",
                asignada ? ultimo.getServicio() : null,
                ultimo == null ? null : ultimo.getUbicacion(),
                asignada ? ultimo.getSupervisor() : null,
                ultimo == null ? null : ultimo.getFechaMovimiento()
        );
    }

    private MovimientoResponse respuestaMovimiento(MovimientoHerramienta movimiento) {
        return new MovimientoResponse(
                movimiento.getId(),
                movimiento.getHerramienta().getCodigoControl(),
                movimiento.getTipo().name(),
                movimiento.getFechaMovimiento(),
                movimiento.getServicio(),
                movimiento.getUbicacion(),
                movimiento.getSupervisor(),
                movimiento.getResponsableMovimiento(),
                movimiento.getObservaciones()
        );
    }

    private boolean estaAsignada(MovimientoHerramienta movimiento) {
        return movimiento != null
                && (movimiento.getTipo() == TipoMovimientoHerramienta.ASIGNACION
                || movimiento.getTipo() == TipoMovimientoHerramienta.REASIGNACION);
    }

    private void validarAlta(CrearHerramientaRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Debes enviar los datos de la herramienta.");
        }
        validarObligatorio(request.codigoControl(), 64, "El número de control interno");
        validarObligatorio(request.descripcion(), 160, "La descripción");
        validarObligatorio(request.marca(), 120, "La marca");
        validarObligatorio(request.modelo(), 120, "El modelo");
        validarObligatorio(request.ubicacionInicial(), 160, "La ubicación inicial");
    }

    private void validarAsignacion(AsignacionRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Debes enviar los datos de la asignación.");
        }
        validarObligatorio(request.servicio(), 160, "El servicio");
        validarObligatorio(request.ubicacion(), 160, "La ubicación");
        validarObligatorio(request.supervisor(), 120, "El supervisor responsable");
        validarLongitudOpcional(request.observaciones(), 500, "Las observaciones");
    }

    private void validarDevolucion(DevolucionRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Debes enviar los datos de la devolución.");
        }
        validarObligatorio(request.ubicacion(), 160, "La ubicación de devolución");
        validarLongitudOpcional(request.responsableMovimiento(), 120, "El responsable de devolución");
        validarLongitudOpcional(request.observaciones(), 500, "Las observaciones");
    }

    private void validarObligatorio(String value, int maxLength, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " es obligatorio.");
        }
        if (value.trim().length() > maxLength) {
            throw new IllegalArgumentException(label + " no debe superar " + maxLength + " caracteres.");
        }
    }

    private void validarLongitudOpcional(String value, int maxLength, String label) {
        if (value != null && value.trim().length() > maxLength) {
            throw new IllegalArgumentException(label + " no debe superar " + maxLength + " caracteres.");
        }
    }

    private String validarIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.trim().length() > 128) {
            throw new IllegalArgumentException(
                    "Debes enviar una clave Idempotency-Key de hasta 128 caracteres."
            );
        }
        return idempotencyKey.trim();
    }

    private String normalizarCodigo(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizarOpcional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private ResponseStatusException claveEnUso() {
        return new ResponseStatusException(
                HttpStatus.CONFLICT, "La clave de idempotencia ya se usó para otra operación.");
    }

    private ResponseStatusException noEncontrada(Long herramientaId) {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND, "No existe la herramienta con ID " + herramientaId + ".");
    }
}
