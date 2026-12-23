# Memoria del Agente — Pañol Central (`panol-ai-stock-manager`)

## Estado actual del proyecto
- **Rama activa:** `develop` en `Jwruiz/panol-ai-stock-manager`.
- **Último commit consolidado:** `8b961f0` — *fix(web): mostrar mensajes claros en faltantes/ambiguedad y ajustar frontend* (23 de diciembre de 2026).
- **Flujo verificado:** salidas de stock, manejo de faltantes/ambigüedad con mensajes amigables en el chat (`@RestControllerAdvice` + lectura del cuerpo de error en el frontend) y descarga de Excel funcionando.

## Hitos recientes en `develop`
- `8b961f0` (2026-12-23): `fix(web): mostrar mensajes claros en faltantes/ambiguedad y ajustar frontend`
- `65fc1db` (2026-12-22): `test(stock): probar bloqueo por id, orden de lineas y concurrencia`
- `b49e297` (2026-12-22): `fix(stock): bloquear producto con findByIdForUpdate y ordenar lineas para evitar deadlocks`
- `be740f6` (2026-12-22): `complementar clases de record para manejar ambiguedades e idenpotencia`
- `1a95f24` (2026-12-03): `security: ocultar credenciales y URLs sensibles, agregar plantilla de configuracion`
- `645de10` (2026-11-23): `feat: MVP control de stock industrial con Spring Boot, Spring AI, Ollama y PostgreSQL`

## Decisiones técnicas clave
- **Errores de dominio vs. error genérico del chat:** las excepciones de validación/estado (`400` / `409`) se devuelven con detalle claro desde el backend y el frontend extrae el mensaje del cuerpo en vez de mostrar únicamente el código HTTP genérico.
- **Concurrencia y bloqueos:** bloqueo por ID (`findByIdForUpdate`) y ordenamiento de líneas/productos para prevenir *deadlocks* en operaciones concurrentes.
- **Idempotencia y `record`:** uso de `record` para modelar ambigüedades e idempotencia, evitando duplicar movimientos o romper transacciones activas.
- **Agente y entorno local:** los archivos `AGENTS.md` (en la raíz del repo) y `docs/memoria-agente.md` se crean y actualizan como contexto persistente sin exigir que **Ollama** (`llama3.2`) actúe como agente pesado de edición de código en hardware local sin GPU dedicada.

## Próximos pasos
1. Crear la rama dedicada `feat/jwt-auth` a partir de `develop`.
2. Implementar autenticación y protección de endpoints con **JWT** en **Spring Boot** y conectar el token en la interfaz web (`jwtToken`).
3. Actualizar este archivo al cerrar cada hito relevante.
