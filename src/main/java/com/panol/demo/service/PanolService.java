package com.panol.demo.service;

import com.panol.demo.dto.ItemMovimientoDTO;
import com.panol.demo.dto.SolicitudStockDTO;
import com.panol.demo.model.MovimientoStock;
import com.panol.demo.model.Producto;
import com.panol.demo.model.TipoMovimiento;
import com.panol.demo.repository.MovimientoStockRepository;
import com.panol.demo.repository.ProductoRepository;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.util.List;

@Service
public class PanolService {

    private final ChatClient chatClient;
    private final ProductoRepository productoRepository;
    private final MovimientoStockRepository movimientoRepository;

    public PanolService(ChatClient.Builder chatClientBuilder,
                        ProductoRepository productoRepository,
                        MovimientoStockRepository movimientoRepository) {
        this.chatClient = chatClientBuilder.build();
        this.productoRepository = productoRepository;
        this.movimientoRepository = movimientoRepository;
    }

    @Transactional
    public String procesarMensajeWhatsApp(String mensajeUsuario) {
        SolicitudStockDTO solicitud = chatClient.prompt()
                .system("""
                    Eres un asistente experto de control de stock industrial.
                    Extrae del mensaje del operador la operación (ENTRADA o SALIDA), el destino/responsable y la lista de productos con su cantidad y unidad.
                    Normaliza los nombres de productos en singular o forma base clara (ej: 'amoladora bosch', 'tornillos').
                    """)
                .user(mensajeUsuario)
                .call()
                .entity(SolicitudStockDTO.class);

        if (solicitud == null || solicitud.items() == null || solicitud.items().isEmpty()) {
            return "⚠️ No pude entender qué productos mover. Probá diciendo algo como: 'Salieron 2 taladros para obra norte'.";
        }

        TipoMovimiento tipo = "ENTRADA".equalsIgnoreCase(solicitud.tipoOperacion())
                ? TipoMovimiento.ENTRADA
                : TipoMovimiento.SALIDA;

        StringBuilder respuesta = new StringBuilder("✅ ¡Recibido! Movimientos registrados:\n");

        for (ItemMovimientoDTO item : solicitud.items()) {
            Producto producto = productoRepository.findByNombreContainingIgnoreCase(item.producto())
                    .orElseGet(() -> {
                        Producto nuevo = new Producto();
                        nuevo.setNombre(item.producto());
                        nuevo.setUnidad(item.unidad() != null ? item.unidad() : "unidades");
                        nuevo.setStockActual(0);
                        return productoRepository.save(nuevo);
                    });

            // Validación de stock negativo en salidas
            if (tipo == TipoMovimiento.SALIDA && producto.getStockActual() < item.cantidad()) {
                TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
                return String.format("❌ Operación cancelada: Stock insuficiente de '%s'. Solicitado: %d, Disponible: %d.",
                        producto.getNombre(), item.cantidad(), producto.getStockActual());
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
            mov.setDestino(solicitud.destino() != null ? solicitud.destino() : "No especificado");
            movimientoRepository.save(mov);

            respuesta.append(String.format("- %s: %d %s (%s). Stock actual: %d\n",
                    producto.getNombre(), item.cantidad(), producto.getUnidad(), tipo, nuevoStock));
        }

        return respuesta.toString();
    }

    public List<Producto> obtenerStockActual() {
        return productoRepository.findAll();
    }
}
