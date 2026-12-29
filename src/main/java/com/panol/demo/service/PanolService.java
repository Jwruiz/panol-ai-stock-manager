package com.panol.demo.service;

import com.panol.demo.dto.ItemMovimientoDTO;
import com.panol.demo.dto.MovimientoStockCommand;
import com.panol.demo.dto.ResultadoStockResponse;
import com.panol.demo.dto.SolicitudStockDTO;
import com.panol.demo.model.MovimientoStock;
import com.panol.demo.model.Producto;
import com.panol.demo.model.TipoMovimiento;
import com.panol.demo.repository.MovimientoStockRepository;
import com.panol.demo.repository.ProductoRepository;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class PanolService {

    private final ChatClient chatClient;
    private final ProductoRepository productoRepository;
    private final MovimientoStockRepository movimientoRepository;
    private final TransactionTemplate transactionTemplate;

    public PanolService(
            ChatClient.Builder chatClientBuilder,
            ProductoRepository productoRepository,
            MovimientoStockRepository movimientoRepository,
            PlatformTransactionManager transactionManager) {
        this.chatClient = chatClientBuilder.build();
        this.productoRepository = productoRepository;
        this.movimientoRepository = movimientoRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Transactional
    public String aplicarMovimiento(MovimientoStockCommand comando) {
        if (comando == null || comando.lineas() == null || comando.lineas().isEmpty()) {
            throw new IllegalArgumentException("El movimiento debe contener al menos una línea");
        }

        boolean esSalida = comando.tipoOperacion() == MovimientoStockCommand.TipoOperacionConfirmada.SALIDA;

        if (esSalida) {
            boolean faltaSupervisor = comando.responsable() == null || comando.responsable().isBlank();
            boolean faltaObraDestino = comando.destino() == null || comando.destino().isBlank();

            if (faltaSupervisor && faltaObraDestino) {
                throw new IllegalArgumentException(
                        "Para registrar una SALIDA faltan el nombre del supervisor y la obra destino."
                );
            }
            if (faltaSupervisor) {
                throw new IllegalArgumentException(
                        "Para registrar una SALIDA falta indicar el nombre del supervisor."
                );
            }
            if (faltaObraDestino) {
                throw new IllegalArgumentException(
                        "Para registrar una SALIDA falta indicar la obra destino."
                );
            }
        }

        // Consolidar cantidades por productoId manteniendo orden ascendente de ID para evitar deadlocks
        Map<Long, Integer> cantidadesPorProducto = new TreeMap<>();
        for (MovimientoStockCommand.LineaMovimientoConfirmada linea : comando.lineas()) {
            cantidadesPorProducto.merge(linea.productoId(), linea.cantidad(), Integer::sum);
        }

        StringBuilder detalle = new StringBuilder();

        for (Map.Entry<Long, Integer> entry : cantidadesPorProducto.entrySet()) {
            Long productoId = entry.getKey();
            int cantidadTotal = entry.getValue();

            Producto producto = productoRepository.findByIdForUpdate(productoId)
                    .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado: " + productoId));

            int stockActual = producto.getStockActual() != null ? producto.getStockActual() : 0;
            if (esSalida && cantidadTotal > stockActual) {
                throw new IllegalStateException(
                        "Stock insuficiente para " + producto.getNombre()
                                + " (disponible: " + stockActual + ", solicitado: " + cantidadTotal + ")"
                );
            }

            int nuevoStock = esSalida ? stockActual - cantidadTotal : stockActual + cantidadTotal;
            producto.setStockActual(nuevoStock);
            productoRepository.save(producto);

            detalle.append("- ")
                    .append(producto.getNombre())
                    .append(": ")
                    .append(cantidadTotal)
                    .append(" ")
                    .append(producto.getUnidad())
                    .append(" (stock restante: ")
                    .append(nuevoStock)
                    .append(")\n");
        }

        String etiquetaOperacion = esSalida ? "SALIDA REGISTRADA" : "ENTRADA REGISTRADA";
        String destinoTexto = (comando.destino() != null && !comando.destino().isBlank())
                ? " - Destino: " + comando.destino()
                : "";
        String supervisorTexto = (esSalida && comando.responsable() != null && !comando.responsable().isBlank())
                ? " - Supervisor: " + comando.responsable()
                : "";

        return etiquetaOperacion + destinoTexto + supervisorTexto + "\n" + detalle.toString().trim();
    }

    public List<Producto> obtenerStockActual() {
        return productoRepository.findAll();
    }

    public ResultadoStockResponse procesarMensajeIdempotente(String mensaje, String idempotencyKey) {
        if (esConsultaStock(mensaje)) {
            String resumenStock = formatearResumenStock(obtenerStockActual());
            return ResultadoStockResponse.procesado(idempotencyKey, resumenStock);
        }

        if (idempotencyKey != null && !idempotencyKey.isBlank()
                && movimientoRepository.existsByIdempotencyKey(idempotencyKey)) {
            return ResultadoStockResponse.duplicado(
                    idempotencyKey,
                    "⚠️ Este mensaje ya fue procesado anteriormente. No se aplicaron cambios duplicados en el stock."
            );
        }

        try {
            SolicitudStockDTO solicitud = extraerSolicitudConIA(mensaje);
            String resumenMovimiento = transactionTemplate.execute(
                    status -> aplicarMovimientos(solicitud, idempotencyKey)
            );
            return ResultadoStockResponse.procesado(idempotencyKey, resumenMovimiento);
        } catch (DataIntegrityViolationException ex) {
            return ResultadoStockResponse.duplicado(
                    idempotencyKey,
                    "⚠️ Envío duplicado detectado en simultáneo. Se evitó registrar el movimiento dos veces."
            );
        } catch (RuntimeException ex) {
            return ResultadoStockResponse.procesado(
                    idempotencyKey,
                    "⚠️ No se pudo interpretar o completar la operación: "
                            + (ex.getMessage() != null && !ex.getMessage().isBlank()
                            ? ex.getMessage()
                            : "verificá que el mensaje sea claro y completo.")
            );
        }
    }

    private String formatearResumenStock(List<Producto> productos) {
        if (productos == null || productos.isEmpty()) {
            return "📦 No hay productos registrados en el stock.";
        }
        StringBuilder sb = new StringBuilder("📦 *Stock actual:*\n");
        for (Producto p : productos) {
            sb.append("- ")
                    .append(p.getNombre())
                    .append(": ")
                    .append(p.getStockActual())
                    .append(" ")
                    .append(p.getUnidad())
                    .append("\n");
        }
        return sb.toString().trim();
    }

    private boolean esConsultaStock(String mensaje) {
        String normalizado = mensaje.trim().toLowerCase(Locale.ROOT);
        return normalizado.equals("stock")
                || normalizado.equals("ver stock")
                || normalizado.startsWith("consultar stock");
    }

    private SolicitudStockDTO extraerSolicitudConIA(String mensaje) {
        List<Producto> productosDisponibles = productoRepository.findAll();

        StringBuilder catalogo = new StringBuilder();
        if (productosDisponibles == null || productosDisponibles.isEmpty()) {
            catalogo.append("Sin productos cargados previamente.");
        } else {
            for (Producto p : productosDisponibles) {
                catalogo.append("- ").append(p.getNombre()).append("\n");
            }
        }

        String systemPrompt = """
                Sos un extractor de movimientos de stock para un pañol industrial.
                Devolvé ÚNICAMENTE un JSON válido y completo para SolicitudStockDTO (cerrá siempre todas las llaves).

                Reglas:
                1. tipoOperacion: ENTRADA, SALIDA o DESCONOCIDO (si no está claro).
                2. cantidad: número entero si aparece en el texto (ej: "salio 1 atornilladora" -> 1; "2 llaves" -> 2). Si falta cantidad, poné null, ambiguo=true y "cantidad" en faltantes.
                3. Si faltan datos clave (como tipo de operación, cantidad o producto) o el mensaje es ambiguo, marcá ambiguo=true, listá los faltantes en faltantes y proponé una pregunta breve en aclaracionSugerida.
                4. No inventes cantidades ni datos que no estén en el mensaje.
                5. Si tipoOperacion es SALIDA, son obligatorios tanto responsable (supervisor) como destino (obra destino). Si falta alguno de los dos, dejalo en null (NO inventes nombres ni obras), marcá ambiguo=true e incluí "supervisor" o "obra destino" en faltantes.

                Catálogo actual:
                %s
                """.formatted(catalogo.toString().trim());

        SolicitudStockDTO extraida = chatClient.prompt()
                .system(systemPrompt)
                .user(mensaje)
                .call()
                .entity(SolicitudStockDTO.class);

        if (extraida == null) {
            return new SolicitudStockDTO(
                    SolicitudStockDTO.TipoOperacion.DESCONOCIDO,
                    null,
                    null,
                    null,
                    true,
                    List.of("operacion", "items"),
                    "No pude interpretar el mensaje. ¿Podés indicar si es entrada o salida, qué material y qué cantidad?",
                    List.of()
            );
        }

        return extraida;
    }

    private String aplicarMovimientos(SolicitudStockDTO solicitud, String idempotencyKey) {
        if (solicitud == null) {
            throw new IllegalArgumentException("La solicitud de movimiento no puede ser nula");
        }

        if (solicitud.ambiguo()
                || solicitud.tipoOperacion() == null
                || solicitud.tipoOperacion() == SolicitudStockDTO.TipoOperacion.DESCONOCIDO) {
            String sugerencia = (solicitud.aclaracionSugerida() != null && !solicitud.aclaracionSugerida().isBlank())
                    ? solicitud.aclaracionSugerida()
                    : "Por favor aclarame si es una ENTRADA o SALIDA, los productos, las cantidades y el destino.";
            return "⚠️ Mensaje ambiguo o incompleto: " + sugerencia;
        }

        boolean esSalida = solicitud.tipoOperacion() == SolicitudStockDTO.TipoOperacion.SALIDA;
        if (esSalida) {
            boolean faltaSupervisor = solicitud.responsable() == null || solicitud.responsable().isBlank();
            boolean faltaObraDestino = solicitud.destino() == null || solicitud.destino().isBlank();

            if (faltaSupervisor && faltaObraDestino) {
                throw new IllegalArgumentException(
                        "Para registrar una SALIDA faltan el nombre del supervisor y la obra destino."
                );
            }
            if (faltaSupervisor) {
                throw new IllegalArgumentException(
                        "Para registrar una SALIDA falta indicar el nombre del supervisor."
                );
            }
            if (faltaObraDestino) {
                throw new IllegalArgumentException(
                        "Para registrar una SALIDA falta indicar la obra destino."
                );
            }
        }

        List<ItemMovimientoDTO> items = solicitud.items();
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("No se detectaron ítems para registrar el movimiento");
        }

        List<Producto> catalogo = productoRepository.findAll();

        Map<Long, Integer> cantidadesPorProducto = new TreeMap<>();
        List<String> itemsNoResueltos = new ArrayList<>();

        for (ItemMovimientoDTO item : items) {
            if (item == null) {
                continue;
            }
            String nombreItem = item.producto() != null ? item.producto().trim() : "";
            Integer cantidadObj = item.cantidad();

            if (nombreItem.isBlank()) {
                itemsNoResueltos.add("ítem sin nombre");
                continue;
            }
            if (cantidadObj == null) {
                throw new IllegalArgumentException(
                        "No pude detectar la cantidad para: " + nombreItem
                                + ". Indicá cuántas unidades querés registrar."
                );
            }
            if (cantidadObj <= 0) {
                throw new IllegalArgumentException(
                        "La cantidad debe ser mayor a cero para: " + nombreItem
                );
            }
            int cantidad = cantidadObj;

            Producto coincidencia = buscarProductoEnCatalogo(catalogo, nombreItem, item.especificacion());
            if (coincidencia == null || coincidencia.getId() == null) {
                String desc = item.especificacion() != null && !item.especificacion().isBlank()
                        ? nombreItem + " (" + item.especificacion().trim() + ")"
                        : nombreItem;
                itemsNoResueltos.add(desc + " x" + cantidad);
                continue;
            }

            cantidadesPorProducto.merge(coincidencia.getId(), cantidad, Integer::sum);
        }

        if (!itemsNoResueltos.isEmpty()) {
            throw new IllegalArgumentException(
                    "No se encontraron en el catálogo: " + String.join(", ", itemsNoResueltos)
            );
        }

        if (cantidadesPorProducto.isEmpty()) {
            throw new IllegalArgumentException("No hay productos válidos para aplicar en el movimiento");
        }

        LocalDateTime fechaMovimiento = LocalDateTime.now();
        TipoMovimiento tipoMovimiento = esSalida ? TipoMovimiento.SALIDA : TipoMovimiento.ENTRADA;
        StringBuilder detalle = new StringBuilder();

        int totalLineas = cantidadesPorProducto.size();
        int indice = 0;

        for (Map.Entry<Long, Integer> entry : cantidadesPorProducto.entrySet()) {
            indice++;
            Long productoId = entry.getKey();
            int cantidadTotal = entry.getValue();

            Producto producto = productoRepository.findByIdForUpdate(productoId)
                    .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado: " + productoId));

            int stockActual = producto.getStockActual() != null ? producto.getStockActual() : 0;
            if (esSalida && cantidadTotal > stockActual) {
                throw new IllegalStateException(
                        "Stock insuficiente para " + producto.getNombre()
                                + " (disponible: " + stockActual + ", solicitado: " + cantidadTotal + ")"
                );
            }

            int nuevoStock = esSalida ? stockActual - cantidadTotal : stockActual + cantidadTotal;
            producto.setStockActual(nuevoStock);
            productoRepository.save(producto);

            MovimientoStock movimiento = new MovimientoStock();
            movimiento.setProducto(producto);
            movimiento.setTipo(tipoMovimiento);
            movimiento.setCantidad(cantidadTotal);
            movimiento.setDestino(solicitud.destino());
            movimiento.setFecha(fechaMovimiento);
            movimiento.setResponsable(solicitud.responsable());
            movimiento.setComprobante(solicitud.comprobante());
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                String claveFila = (totalLineas == 1)
                        ? idempotencyKey
                        : idempotencyKey + "#" + indice;
                movimiento.setIdempotencyKey(claveFila);
            }

            movimientoRepository.save(movimiento);

            detalle.append("- ")
                    .append(producto.getNombre())
                    .append(": ")
                    .append(cantidadTotal)
                    .append(" ")
                    .append(producto.getUnidad())
                    .append(" (stock restante: ")
                    .append(nuevoStock)
                    .append(")\n");
        }

        String etiqueta = esSalida ? "SALIDA REGISTRADA" : "ENTRADA REGISTRADA";
        String destinoTexto = (solicitud.destino() != null && !solicitud.destino().isBlank())
                ? " - Destino: " + solicitud.destino()
                : "";
        String supervisorTexto = (esSalida && solicitud.responsable() != null && !solicitud.responsable().isBlank())
                ? " - Supervisor: " + solicitud.responsable()
                : "";

        return etiqueta + destinoTexto + supervisorTexto + "\n" + detalle.toString().trim();
    }

    private Producto buscarProductoEnCatalogo(List<Producto> catalogo, String producto, String especificacion) {
        if (catalogo == null || catalogo.isEmpty()) {
            return null;
        }
        String normProducto = normalizarYBase(producto);
        String normConEsp = (especificacion != null && !especificacion.isBlank())
                ? normalizarYBase(producto + " " + especificacion)
                : normProducto;

        // 1. Coincidencia exacta con especificación
        for (Producto p : catalogo) {
            if (p.getNombre() != null && normalizarYBase(p.getNombre()).equals(normConEsp)) {
                return p;
            }
        }
        // 2. Coincidencia exacta por nombre de producto (normalizado y en singular)
        for (Producto p : catalogo) {
            if (p.getNombre() != null && normalizarYBase(p.getNombre()).equals(normProducto)) {
                return p;
            }
        }
        // 3. Coincidencia parcial (contiene)
        for (Producto p : catalogo) {
            if (p.getNombre() != null) {
                String normCatalogo = normalizarYBase(p.getNombre());
                if (normCatalogo.contains(normProducto) || normProducto.contains(normCatalogo)
                        || normCatalogo.contains(normConEsp) || normConEsp.contains(normCatalogo)) {
                    return p;
                }
            }
        }
        return null;
    }

    private String normalizarYBase(String texto) {
        if (texto == null) {
            return "";
        }
        String sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();

        String[] palabras = sinAcentos.split(" ");
        StringBuilder sb = new StringBuilder();
        for (String palabra : palabras) {
            if (palabra.length() > 3 && palabra.endsWith("s")) {
                palabra = palabra.substring(0, palabra.length() - 1);
            }
            if (!sb.isEmpty()) {
                sb.append(" ");
            }
            sb.append(palabra);
        }
        return sb.toString();
    }
}