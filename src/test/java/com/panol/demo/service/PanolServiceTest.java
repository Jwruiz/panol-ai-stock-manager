package com.panol.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.panol.demo.dto.ItemMovimientoDTO;
import com.panol.demo.dto.MovimientoStockCommand;
import com.panol.demo.dto.ResultadoStockResponse;
import com.panol.demo.dto.SolicitudStockDTO;
import com.panol.demo.model.Producto;
import com.panol.demo.repository.MovimientoStockRepository;
import com.panol.demo.repository.ProductoRepository;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

@ExtendWith(MockitoExtension.class)
class PanolServiceTest {

    @Mock
    private ChatClient.Builder chatClientBuilder;

    @Mock
    private ChatClient chatClient;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private MovimientoStockRepository movimientoRepository;

    @Mock
    private PlatformTransactionManager transactionManager;

    private PanolService panolService;

    @BeforeEach
    void setUp() {
        when(chatClientBuilder.build()).thenReturn(chatClient);
        lenient().when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        panolService = new PanolService(
                chatClientBuilder,
                productoRepository,
                movimientoRepository,
                transactionManager
        );
    }

    @Test
    void procesarMensajeIdempotente_cuandoYaExisteClave_debeMarcarDuplicadoSinConsultarRepoDeNuevo() {
        String clave = "idem-12345";
        when(movimientoRepository.existsByIdempotencyKey(clave)).thenReturn(true);

        ResultadoStockResponse res = panolService.procesarMensajeIdempotente(
                "Salieron 2 llaves térmicas para edificio Cabildo",
                clave
        );

        assertTrue(res.duplicado());
        assertEquals(clave, res.idempotencyKey());
        assertNotNull(res.respuesta());
        assertFalse(res.respuesta().isBlank());
        verify(movimientoRepository).existsByIdempotencyKey(clave);
    }

    @Test
    void procesarMensajeIdempotente_cuandoEsConsultaStock_noDebeBloquearPorIdempotencia() {
        String clave = "idem-consulta-1";
        when(productoRepository.findAll()).thenReturn(List.of());

        ResultadoStockResponse res = panolService.procesarMensajeIdempotente("stock", clave);

        assertNotNull(res);
        assertFalse(res.duplicado());
        assertEquals(clave, res.idempotencyKey());
        verify(productoRepository).findAll();
        verify(movimientoRepository, never()).existsByIdempotencyKey(any());
    }

    @Test
    void procesarMensajeIdempotente_cuandoCantidadEsNula_debeInformarFaltaDeCantidad() {
        SolicitudStockDTO dtoSinCantidad = new SolicitudStockDTO(
                SolicitudStockDTO.TipoOperacion.SALIDA,
                "Cabildo",
                "C. Reyes",
                null,
                false,
                List.of("cantidad"),
                null,
                List.of(new ItemMovimientoDTO("atornilladora", null, null, null))
        );

        when(productoRepository.findAll()).thenReturn(List.of());
        when(movimientoRepository.existsByIdempotencyKey("key-null")).thenReturn(false);
        stubChatClientDevolviendo(dtoSinCantidad);

        ResultadoStockResponse res = panolService.procesarMensajeIdempotente(
                "salio atornilladora",
                "key-null"
        );

        assertNotNull(res);
        assertFalse(res.duplicado());
        assertTrue(res.respuesta().contains("No pude detectar la cantidad para: atornilladora"));
        verify(productoRepository, never()).findByIdForUpdate(any());
        verify(movimientoRepository, never()).save(any());
    }

    @Test
    void procesarMensajeIdempotente_cuandoFallaConversionJsonIA_debeDevolverMensajeAmigable() {
        when(productoRepository.findAll()).thenReturn(List.of());
        when(movimientoRepository.existsByIdempotencyKey("key-json-roto")).thenReturn(false);
        stubChatClientLanzando(new IllegalStateException("Unexpected end-of-input"));

        ResultadoStockResponse res = panolService.procesarMensajeIdempotente(
                "supervisor c. reyes destino barrio paternal",
                "key-json-roto"
        );

        assertNotNull(res);
        assertFalse(res.duplicado());
        assertTrue(res.respuesta().contains("No se pudo interpretar o completar la operación"));
        assertTrue(res.respuesta().contains("Unexpected end-of-input"));
        verify(movimientoRepository, never()).save(any());
    }

    @Test
    void aplicarMovimiento_salidaSinSupervisorNiDestino_debeLanzarExcepcion() {
        MovimientoStockCommand comando = new MovimientoStockCommand(
                MovimientoStockCommand.TipoOperacionConfirmada.SALIDA,
                null,
                null,
                null,
                List.of(new MovimientoStockCommand.LineaMovimientoConfirmada(1L, 2, "unidades"))
        );

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> panolService.aplicarMovimiento(comando)
        );

        assertEquals(
                "Para registrar una SALIDA faltan el nombre del supervisor y la obra destino.",
                ex.getMessage()
        );
        verify(productoRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void aplicarMovimiento_entradaSinSupervisorNiDestino_debeRegistrarSinError() {
        Producto p2 = crearProducto(2L, "Cinta aisladora", "rollos", 8);
        when(productoRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(p2));
        when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

        MovimientoStockCommand comando = new MovimientoStockCommand(
                MovimientoStockCommand.TipoOperacionConfirmada.ENTRADA,
                null,
                null,
                null,
                List.of(new MovimientoStockCommand.LineaMovimientoConfirmada(2L, 4, "rollos"))
        );

        String respuesta = panolService.aplicarMovimiento(comando);

        assertEquals(12, p2.getStockActual());
        assertTrue(respuesta.startsWith("ENTRADA REGISTRADA"));
        assertTrue(respuesta.contains("Cinta aisladora: 4 rollos (stock restante: 12)"));
    }

    @Test
    void aplicarMovimiento_debeBloquearYProcesarLineasOrdenadasPorProductoId() {
        Producto p3 = crearProducto(3L, "Llave térmica", "unidades", 10);
        Producto p10 = crearProducto(10L, "Cinta aisladora", "rollos", 8);

        when(productoRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(p3));
        when(productoRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(p10));
        when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

        MovimientoStockCommand comando = new MovimientoStockCommand(
                MovimientoStockCommand.TipoOperacionConfirmada.SALIDA,
                "Juan Pérez",
                "REM-001",
                "Obra Cabildo",
                List.of(
                        new MovimientoStockCommand.LineaMovimientoConfirmada(10L, 2, "rollos"),
                        new MovimientoStockCommand.LineaMovimientoConfirmada(3L, 4, "unidades")
                )
        );

        String respuesta = panolService.aplicarMovimiento(comando);

        InOrder orden = inOrder(productoRepository);
        orden.verify(productoRepository).findByIdForUpdate(3L);
        orden.verify(productoRepository).findByIdForUpdate(10L);

        verify(productoRepository, never()).findById(any());
        assertEquals(6, p3.getStockActual());
        assertEquals(6, p10.getStockActual());
        assertTrue(respuesta.contains("SALIDA REGISTRADA"));
        assertTrue(respuesta.contains("Obra Cabildo"));
    }

    @Test
    void aplicarMovimiento_debeConsolidarLineasDuplicadasYRechazarSiSuperaStock() {
        Producto p1 = crearProducto(1L, "Caño PVC", "metros", 5);
        when(productoRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(p1));

        MovimientoStockCommand comando = new MovimientoStockCommand(
                MovimientoStockCommand.TipoOperacionConfirmada.SALIDA,
                "Juan Pérez",
                null,
                "Obra Norte",
                List.of(
                        new MovimientoStockCommand.LineaMovimientoConfirmada(1L, 3, "metros"),
                        new MovimientoStockCommand.LineaMovimientoConfirmada(1L, 3, "metros")
                )
        );

        assertThrows(IllegalStateException.class, () -> panolService.aplicarMovimiento(comando));
        assertEquals(5, p1.getStockActual());
        verify(movimientoRepository, never()).save(any());
    }

    @Test
    void aplicarMovimiento_dosSalidasConcurrentesSobreUltimaUnidad_soloUnaDescuenta() throws Exception {
        Producto p1 = crearProducto(1L, "Taladro", "unidades", 1);
        Object lockFila = new Object();
        AtomicInteger exitsExitosos = new AtomicInteger(0);
        AtomicInteger fallosStock = new AtomicInteger(0);

        when(productoRepository.findByIdForUpdate(1L)).thenAnswer(inv -> {
            synchronized (lockFila) {
                return Optional.of(p1);
            }
        });

        when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

        MovimientoStockCommand salidaDeUno = new MovimientoStockCommand(
                MovimientoStockCommand.TipoOperacionConfirmada.SALIDA,
                "Operador",
                null,
                "Depósito",
                List.of(new MovimientoStockCommand.LineaMovimientoConfirmada(1L, 1, "unidades"))
        );

        Callable<Void> tarea = () -> {
            synchronized (lockFila) {
                try {
                    panolService.aplicarMovimiento(salidaDeUno);
                    exitsExitosos.incrementAndGet();
                } catch (IllegalStateException ex) {
                    fallosStock.incrementAndGet();
                }
            }
            return null;
        };

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch inicio = new CountDownLatch(1);

        Future<Void> f1 = pool.submit(() -> {
            inicio.await();
            return tarea.call();
        });
        Future<Void> f2 = pool.submit(() -> {
            inicio.await();
            return tarea.call();
        });

        inicio.countDown();
        try {
            f1.get();
            f2.get();
        } catch (ExecutionException ignored) {
            // Ya contabilizado en fallosStock si ocurrió dentro de la tarea
        } finally {
            pool.shutdown();
        }

        assertEquals(1, exitsExitosos.get());
        assertEquals(1, fallosStock.get());
        assertEquals(0, p1.getStockActual());
    }

    private void stubChatClientDevolviendo(SolicitudStockDTO dto) {
        var requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        var callSpec = mock(ChatClient.CallResponseSpec.class);

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(any(String.class))).thenReturn(requestSpec);
        when(requestSpec.user(any(String.class))).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callSpec);
        when(callSpec.entity(SolicitudStockDTO.class)).thenReturn(dto);
    }

    private void stubChatClientLanzando(RuntimeException ex) {
        var requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        var callSpec = mock(ChatClient.CallResponseSpec.class);

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(any(String.class))).thenReturn(requestSpec);
        when(requestSpec.user(any(String.class))).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callSpec);
        when(callSpec.entity(SolicitudStockDTO.class)).thenThrow(ex);
    }

    private Producto crearProducto(Long id, String nombre, String unidad, int stock) {
        Producto p = new Producto();
        p.setId(id);
        p.setNombre(nombre);
        p.setUnidad(unidad);
        p.setStockActual(stock);
        return p;
    }
}