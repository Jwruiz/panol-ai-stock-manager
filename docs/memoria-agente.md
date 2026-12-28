## Rama actual: herramientas (en desarrollo sobre base de `feat/jwt-auth`)

### Contexto heredado y consolidado
- Reglas de movimiento: `SALIDA` exige `supervisor` (`responsable`) y `obra destino` (`destino`); `ENTRADA` no bloquea si faltan esos campos.
- Validación de cantidades: `cantidad == null` informa explícitamente que falta indicar la cantidad; `cantidad <= 0` se rechaza.
- Resguardo ante IA local: se capturan fallos de conversión/JSON cortado de Ollama (`llama3.2`) devolviendo un mensaje controlado en `PanolService`.
- Pruebas unitarias en `PanolServiceTest` cubriendo idempotencia, orden de bloqueo (`findByIdForUpdate`), consolidación, concurrencia y `ChatClient` mockeado.

### Alcance de la rama de herramientas
- Registrar retiros de herramientas con **fecha de retiro**, **obra/destino** y **supervisor/responsable**, diferenciando el seguimiento de herramientas frente a consumibles/materiales generales.
- Soportar devoluciones/reingresos y consultas del estado actual de herramientas en obra o por supervisor.
- Mantener consistencia transaccional (`@Transactional`) y soporte de idempotencia en cada operación.