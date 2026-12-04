package com.panol.demo.service;

import com.panol.demo.dto.ItemMovimientoDTO;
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
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.util.List;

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

    @Transactional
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

        // 3. Procesamiento con Ollama
        SolicitudStockDTO solicitud = chatClient.prompt()
                .system("""
                    Eres un asistente experto de control de stock para mantenimiento edilicio.
                    Analiza el mensaje del operador y extrae:
                    - tipoOperacion: DEBE ser estrictamente uno de estos tres valores:
                      * "ENTRADA" -> si indica ingreso, entrada, entraron, ingresaron, llegaron, compra, reposición, alta o devolución al pañol.
                      * "SALIDA" -> si indica salida, salieron, retiro, retiraron, llevé, usé, entrega a obra o baja.
                      * "DESCONOCIDO" -> si el mensaje NO aclara explícitamente si el material entra o sale (ej: "3 taladros", "cinta aisladora"). NO adivines ni asumas SALIDA por defecto.
                    - destino: el edificio, consorcio, obra o responsable mencionado (si no se menciona, devuelve "No especificado").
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

        // 4. Validación estricta de operación (nunca asume SALIDA por defecto)
        String op = solicitud.tipoOperacion() != null ? solicitud.tipoOperacion().trim().toUpperCase() : "";
        TipoMovimiento tipo;

        if (op.contains("ENTRADA") || op.contains("INGRES") || op.contains("ALTA") || op.contains("COMPR") || op.contains("REPOS")) {
            tipo = TipoMovimiento.ENTRADA;
        } else if (op.contains("SALIDA") || op.contains("EGRES") || op.contains("RETIR") || op.contains("BAJA") || op.contains("ENTREG")) {
            tipo = TipoMovimiento.SALIDA;
        } else {
            return "❓ *Falta aclarar el tipo de operación*\n" +
                    "Detecté los materiales, pero no me quedó claro si es un *INGRESO (entrada)* o una *SALIDA (retiro a obra)*.\n\n" +
                    "Por favor, repetí el mensaje indicando la acción (ej: _\"Ingreso de 3 atornilladoras\"_ o _\"Salida de 3 atornilladoras\"_).";
        }

        String destinoTexto = (solicitud.destino() != null && !solicitud.destino().isBlank())
                ? solicitud.destino()
                : "No especificado";

        StringBuilder respuesta = new StringBuilder();
        respuesta.append(tipo == TipoMovimiento.ENTRADA ? "📥 *ENTRADA REGISTRADA*\n" : "📤 *SALIDA REGISTRADA*\n");
        respuesta.append("📍 *Destino/Obra:* ").append(destinoTexto).append("\n\n");

        for (ItemMovimientoDTO item : solicitud.items()) {
            // Validar que el producto tenga nombre y una cantidad mayor a 0
            if (item.producto() == null || item.producto().isBlank() || item.cantidad() == null || item.cantidad() <= 0) {
                TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
                return "⚠️ *Falta aclarar la cantidad o el nombre del material.*\n" +
                        "Indicá un número mayor a cero (ej: _\"Ingreso de 3 atornilladoras Dewalt\"_).";
            }

            Producto producto = productoRepository.findByNombreContainingIgnoreCase(item.producto())
                    .orElseGet(() -> {
                        Producto nuevo = new Producto();
                        nuevo.setNombre(item.producto());
                        nuevo.setUnidad(item.unidad() != null && !item.unidad().isBlank() ? item.unidad() : "unidades");
                        nuevo.setStockActual(0);
                        return productoRepository.save(nuevo);
                    });

            if (tipo == TipoMovimiento.SALIDA && producto.getStockActual() < item.cantidad()) {
                TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
                return String.format("❌ *Operación cancelada*\nStock insuficiente de *%s*.\n• Solicitado: %d %s\n• Disponible: %d %s",
                        producto.getNombre(), item.cantidad(), producto.getUnidad(), producto.getStockActual(), producto.getUnidad());
            }

            int nuevoStock = (tipo == TipoMovimiento.ENTRADA)
                    ? producto.getStockActual() + item.cantidad()
                    : producto.getStockActual() - item.cantidad();

            producto.setStockActual(nuevoStock);
            productoRepository.save(producto);

            MovimientoStock mov = new MovimientoStock();
            mov.setProducto(producto);
            mov.setTipo(tipo);
            mov.setCantidad(item.cantidad());
            mov.setDestino(destinoTexto);
            movimientoRepository.save(mov);

            respuesta.append(String.format("• *%s:* %d %s\n   └ Stock restante: *%d %s*",
                    producto.getNombre().toUpperCase(), item.cantidad(), producto.getUnidad(), nuevoStock, producto.getUnidad()));

            if (nuevoStock <= 5) {
                respuesta.append(" ⚠️ _(Stock bajo - Reponer)_");
            }
            respuesta.append("\n");
        }

        return respuesta.toString();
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
