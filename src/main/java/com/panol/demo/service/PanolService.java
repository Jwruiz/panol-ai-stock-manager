package com.panol.demo.service;

import com.panol.demo.dto.ItemMovimientoDTO;
import com.panol.demo.dto.MovimientoStockCommand;
import com.panol.demo.dto.SolicitudStockDTO;
import com.panol.demo.model.MovimientoStock;
import com.panol.demo.model.Producto;
import com.panol.demo.model.TipoMovimiento;
import com.panol.demo.repository.MovimientoStockRepository;
import com.panol.demo.repository.ProductoRepository;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class PanolService {

    private final ChatClient chatClient;
    private final ProductoRepository productoRepository;
    private final MovimientoStockRepository movimientoRepository;

    @Value("${app.public.url:http://localhost:8080}")
    private String publicUrl;

    public PanolService(ChatClient.Builder chatClientBuilder,
                        ProductoRepository productoRepository,
                        MovimientoStockRepository movimientoRepository) {
        this.chatClient = chatClientBuilder.build();
        this.productoRepository = productoRepository;
        this.movimientoRepository = movimientoRepository;
    }

    public String procesarMensajeWhatsApp(String mensajeUsuario) {
        String textoLimpio = mensajeUsuario.trim().toLowerCase();

        // 1. Atajo rápido para pedir el Excel sin pasar por la IA
        if (textoLimpio.contains("excel") || textoLimpio.contains("reporte") || textoLimpio.contains("planilla")) {
            return "📊 *Reporte de Inventario listo*\n" +
                    "Descargá la planilla actualizada con stock y movimientos desde acá:\n" +
                    publicUrl + "/api/inventario/excel";
        }

        // 2. Atajo rápido para consultar el stock por chat
        if (textoLimpio.equals("stock") || textoLimpio.contains("ver inventario")) {
            return generarResumenStockTexto();
        }

        // 3. Procesamiento con Ollama vía Spring AI
        SolicitudStockDTO solicitud = chatClient.prompt()
                .system("""
                    Eres un asistente experto de control de stock para mantenimiento edilicio.
                    Analiza el mensaje del operador y extrae:
                    - tipoOperacion: DEBE ser estrictamente uno de estos tres valores:
                      * "ENTRADA" -> si indica ingreso, entrada, entraron, ingresaron, llegaron, compra, reposición, alta o devolución al pañol.
                      * "SALIDA" -> si indica salida, salieron, retiro, retiraron, llevé, usé, entrega a obra o baja.
                      * "DESCONOCIDO" -> si el mensaje NO aclara explícitamente si el material entra o sale (ej: "3 taladros", "cinta aisladora"). NO adivines ni asumas SALIDA por defecto.
                    - destino: el edificio, consorcio, obra o ubicación mencionada (si no se menciona, devuelve "No especificado").
                    - responsable: nombre o rol de quien retira, entrega, solicita o reporta el movimiento si aparece explícito (si no se menciona, devuelve null).
                    - comprobante: número o referencia de remito, vale, factura, orden o comprobante si aparece explícito (si no se menciona, devuelve null).
                    - ambiguo: true si falta información clave o si el mensaje es ambiguo o incompleto; false si está claro.
                    - faltantes: lista de datos faltantes si aplica (ej: "CANTIDAD", "DESTINO", "ESPECIFICACION", "TIPO_MOVIMIENTO"); vacía si no falta nada.
                    - aclaracionSugerida: pregunta breve para pedir el dato faltante, o cadena vacía si no hace falta aclarar.
                    - items: lista de productos con su cantidad y unidad, normalizando el nombre en singular (ej: 'atornilladora dewalt', 'llave termica').
                    """)
                .user(mensajeUsuario)
                .call()
                .entity(SolicitudStockDTO.class);

        if (solicitud == null || solicitud.items() == null || solicitud.items().isEmpty()) {
            return "🤔 *No pude identificar los materiales.*\n" +
                    "Por favor, aclarame:\n" +
                    "• ¿Es un *ingreso* o una *salida*?\n" +
                    "• ¿Qué *material* y *cantidad*?\n\n" +
                    "_Ejemplo: \"Ingreso de 3 atornilladoras Dewalt\" o \"Salida de 2 térmicas para edificio Cabildo\"._";
        }

        // 4. Chequeo de ambigüedad o campos faltantes reportados por la extracción
        if (solicitud.ambiguo() || (solicitud.faltantes() != null && !solicitud.faltantes().isEmpty())) {
            String detalle = (solicitud.aclaracionSugerida() != null && !solicitud.aclaracionSugerida().isBlank())
                    ? solicitud.aclaracionSugerida().trim()
                    : "Indicá si es *ingreso* o *salida*, qué *material*, qué *cantidad* y para qué *destino*.";
            return "⚠️ *Mensaje incompleto o ambiguo*\n" + detalle;
        }

        // 5. Validación estricta de operación y mapeo a TipoOperacionConfirmada
        SolicitudStockDTO.TipoOperacion op = solicitud.tipoOperacion();
        MovimientoStockCommand.TipoOperacionConfirmada tipoConfirmado;
        TipoMovimiento tipoModelo;

        if (op == SolicitudStockDTO.TipoOperacion.ENTRADA) {
            tipoConfirmado = MovimientoStockCommand.TipoOperacionConfirmada.ENTRADA;
            tipoModelo = TipoMovimiento.ENTRADA;
        } else if (op == SolicitudStockDTO.TipoOperacion.SALIDA) {
            tipoConfirmado = MovimientoStockCommand.TipoOperacionConfirmada.SALIDA;
            tipoModelo = TipoMovimiento.SALIDA;
        } else {
            return "❓ *Falta aclarar el tipo de operación*\n" +
                    "Detecté los materiales, pero no me quedó claro si es un *INGRESO (entrada)* o una *SALIDA (retiro a obra)*.\n\n" +
                    "Por favor, repetí el mensaje indicando la acción (ej: _\"Ingreso de 3 atornilladoras\"_ o _\"Salida de 3 atornilladoras\"_).";
        }

        String responsableTexto = (solicitud.responsable() != null && !solicitud.responsable().isBlank())
                ? solicitud.responsable().trim()
                : null;

        String comprobanteTexto = (solicitud.comprobante() != null && !solicitud.comprobante().isBlank())
                ? solicitud.comprobante().trim()
                : null;

        String destinoTexto = (solicitud.destino() != null && !solicitud.destino().isBlank())
                ? solicitud.destino().trim()
                : "No especificado";

        // 6. Validación de ítems y detección de ambigüedad en catálogo antes de descontar
        List<MovimientoStockCommand.LineaMovimientoConfirmada> lineasValidas = new ArrayList<>();

        for (ItemMovimientoDTO item : solicitud.items()) {
            if (item.producto() == null || item.producto().isBlank() || item.cantidad() == null || item.cantidad() <= 0) {
                return "⚠️ *Falta aclarar la cantidad o el nombre del material.*\n" +
                        "Indicá un número mayor a cero (ej: _\"Ingreso de 3 atornilladoras Dewalt\"_).";
            }

            String nombreBuscado = item.producto().trim();
            List<Producto> coincidencias = productoRepository.findAllByNombreContainingIgnoreCase(nombreBuscado);

            if (coincidencias.size() > 1) {
                StringBuilder opciones = new StringBuilder(
                        "⚠️ *Mensaje ambiguo: encontré más de un producto parecido a \"" + nombreBuscado + "\":*\n");
                for (Producto p : coincidencias) {
                    opciones.append("• ")
                            .append(p.getNombre())
                            .append(" (")
                            .append(p.getStockActual())
                            .append(" ")
                            .append(p.getUnidad())
                            .append(")\n");
                }
                opciones.append("\nAclarame cuál querés mover para registrar el movimiento.");
                return opciones.toString();
            }

            Producto producto = coincidencias.isEmpty()
                    ? crearProductoNuevo(nombreBuscado, item.unidad())
                    : coincidencias.get(0);

            if (tipoModelo == TipoMovimiento.SALIDA && producto.getStockActual() < item.cantidad()) {
                return String.format("❌ *Operación cancelada*\nStock insuficiente de *%s*.\n• Solicitado: %d %s\n• Disponible: %d %s",
                        producto.getNombre(), item.cantidad(), producto.getUnidad(), producto.getStockActual(), producto.getUnidad());
            }

            String unidadFinal = (item.unidad() != null && !item.unidad().isBlank())
                    ? item.unidad().trim()
                    : producto.getUnidad();

            lineasValidas.add(new MovimientoStockCommand.LineaMovimientoConfirmada(
                    producto.getId(),
                    item.cantidad(),
                    unidadFinal
            ));
        }

        // 7. Construir el comando validado en el orden exacto de MovimientoStockCommand
        MovimientoStockCommand comando = new MovimientoStockCommand(
                tipoConfirmado,
                responsableTexto,
                comprobanteTexto,
                destinoTexto,
                lineasValidas
        );
        return aplicarMovimiento(comando);
    }


    @Transactional
    public String aplicarMovimiento(MovimientoStockCommand comando) {
        boolean esEntrada = comando.tipoOperacion() == MovimientoStockCommand.TipoOperacionConfirmada.ENTRADA;
        TipoMovimiento tipoModelo = esEntrada ? TipoMovimiento.ENTRADA : TipoMovimiento.SALIDA;

        StringBuilder respuesta = new StringBuilder();
        respuesta.append(esEntrada ? "📥 *ENTRADA REGISTRADA*\n" : "📤 *SALIDA REGISTRADA*\n");
        respuesta.append("📍 *Destino/Obra:* ").append(comando.destino()).append("\n");
        if (comando.responsable() != null) {
            respuesta.append("👷 *Responsable:* ").append(comando.responsable()).append("\n");
        }
        if (comando.comprobante() != null) {
            respuesta.append("🧾 *Comprobante:* ").append(comando.comprobante()).append("\n");
        }
        respuesta.append("\n");

        // 1. Consolidar por productoId (si hay duplicados) y ordenar por productoId para adquirir locks en orden fijo
        Map<Long, MovimientoStockCommand.LineaMovimientoConfirmada> consolidadas = new LinkedHashMap<>();
        comando.lineas().stream()
                .sorted(Comparator.comparing(
                        MovimientoStockCommand.LineaMovimientoConfirmada::productoId,
                        Comparator.nullsLast(Comparator.naturalOrder())
                ))
                .forEach(linea -> consolidadas.merge(
                        linea.productoId(),
                        linea,
                        (existente, nueva) -> new MovimientoStockCommand.LineaMovimientoConfirmada(
                                existente.productoId(),
                                existente.cantidad() + nueva.cantidad(),
                                existente.unidad()
                        )
                ));

        // 2. Adquirir locks pesimistas siempre en orden ascendente de productoId
        for (MovimientoStockCommand.LineaMovimientoConfirmada linea : consolidadas.values()) {
            Producto producto = productoRepository.findByIdForUpdate(linea.productoId())
                    .orElseThrow(() -> new IllegalStateException(
                            "Producto no encontrado al aplicar movimiento: " + linea.productoId()));

            if (!esEntrada && producto.getStockActual() < linea.cantidad()) {
                throw new IllegalStateException("Stock insuficiente para " + producto.getNombre());
            }

            int nuevoStock = esEntrada
                    ? producto.getStockActual() + linea.cantidad()
                    : producto.getStockActual() - linea.cantidad();

            producto.setStockActual(nuevoStock);
            productoRepository.save(producto);

            MovimientoStock mov = new MovimientoStock();
            mov.setProducto(producto);
            mov.setTipo(tipoModelo);
            mov.setCantidad(linea.cantidad());
            mov.setDestino(comando.destino());
            mov.setResponsable(comando.responsable());
            mov.setComprobante(comando.comprobante());
            movimientoRepository.save(mov);

            respuesta.append(String.format("• *%s:* %d %s\n   └ Stock restante: *%d %s*",
                    producto.getNombre().toUpperCase(), linea.cantidad(), linea.unidad(), nuevoStock, producto.getUnidad()));

            if (nuevoStock <= 5) {
                respuesta.append(" ⚠️ _(Stock bajo - Reponer)_");
            }
            respuesta.append("\n");
        }

        return respuesta.toString();
    }
    private Producto crearProductoNuevo(String nombre, String unidad) {
        Producto nuevo = new Producto();
        nuevo.setNombre(nombre);
        nuevo.setUnidad((unidad != null && !unidad.isBlank()) ? unidad.trim() : "unidades");
        nuevo.setStockActual(0);
        return productoRepository.save(nuevo);
    }

    private String generarResumenStockTexto() {
        List<Producto> productos = productoRepository.findAll();
        if (productos.isEmpty()) {
            return "📦 El inventario está vacío todavía.";
        }
        StringBuilder sb = new StringBuilder("📦 *STOCK ACTUAL EN PAÑOL*\n\n");
        for (Producto p : productos) {
            sb.append(String.format("• *%s:* %d %s", p.getNombre().toUpperCase(), p.getStockActual(), p.getUnidad()));
            if (p.getStockActual() <= 5) sb.append(" ⚠️");
            sb.append("\n");
        }
        sb.append("\n_Escribí *excel* para descargar la planilla completa._");
        return sb.toString();
    }

    public List<Producto> obtenerStockActual() {
        return productoRepository.findAll();
    }
}