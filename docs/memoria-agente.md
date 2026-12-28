# Memoria del Agente — Pañol Central (`panol-ai-stock-manager`)

## Estado actual del proyecto
- **Rama de integración:** `develop` en `Jwruiz/panol-ai-stock-manager`.
- **Último commit consolidado en `develop`:** `8b961f0` — *fix(web): mostrar mensajes claros en faltantes/ambiguedad y ajustar frontend* (23 de diciembre de 2026).
- **Flujo verificado:** salidas de stock, manejo de faltantes/ambigüedad con mensajes amigables en el chat (`@RestControllerAdvice` + lectura del cuerpo de error en el frontend), bloqueo por ID con ordenamiento de líneas y descarga de Excel funcionando.

## Hitos consolidados en `develop`
- `8b961f0` (2026-12-23): `fix(web): mostrar mensajes claros en faltantes/ambiguedad y ajustar frontend`
- `65fc1db` (2026-12-22): `test(stock): probar bloqueo por id, orden de lineas y concurrencia`
- `b49e297` (2026-12-22): `fix(stock): bloquear producto con findByIdForUpdate y ordenar lineas para evitar deadlocks`
- `be740f6` (2026-12-22): `complementar clases de record para manejar ambiguedades e idenpotencia`
- `1a95f24` (2026-12-03): `security: ocultar credenciales y URLs sensibles, agregar plantilla de configuracion`
- `645de10` (2026-11-23): `feat: MVP control de stock industrial con Spring Boot, Spring AI, Ollama y PostgreSQL`

## Decisiones técnicas y pruebas recientes (2026-12-28)
- **Pruebas de perfiles (`OPERATOR` y `VIEWER`):** perfil visor verificado en base; queda pendiente sumar consultas de herramientas y remitos en ambos perfiles.
- **Validación en ingresos de operador:** exigir **nombre del supervisor** y **obra destino** cuando falten (vía regla de negocio en backend antes de persistir y extracción sin inventar valores en Spring AI + **Ollama** / `llama3.2`), devolviendo mensajes claros al chat.
- **Errores de dominio vs. error genérico del chat:** las excepciones de validación/estado (`400` / `409`) se devuelven con detalle claro desde el backend y el frontend extrae el mensaje del cuerpo en vez de mostrar únicamente el código HTTP genérico.
- **Concurrencia y bloqueos:** bloqueo por ID (`findByIdForUpdate`) y ordenamiento de líneas/productos para prevenir *deadlocks* en operaciones concurrentes.
- **Idempotencia y `record`:** uso de `record` para modelar ambigüedades e idempotencia, evitando duplicar movimientos o romper transacciones activas.
- **Agente y entorno local:** los archivos `AGENTS.md` (en la raíz del repo) y `docs/memoria-agente.md` se crean y actualizan como contexto persistente sin exigir que **Ollama** (`llama3.2`) actúe como agente pesado de edición de código en hardware local sin GPU dedicada.

## Próximos pasos desde `develop`
1. Integrar mediante PR o *merge* `feat/jwt-auth` (autenticación JWT, seguridad stateless, roles `OPERATOR`/`VIEWER`, UI asociada y validación de supervisor/obra destino en ingresos) una vez validada.
2. Abrir una rama dedicada para el flujo de **completar remitos** con entradas/salidas y su consulta.
3. Abrir una rama dedicada para el seguimiento de **herramientas** (**fecha de retiro**, **obra**, **supervisor**, ubicación/devolución) y su consulta.