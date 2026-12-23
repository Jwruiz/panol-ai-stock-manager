# Memoria del Agente — Pañol Central (`panol-ai-stock-manager`)

## Estado actual del proyecto
- **Rama activa de trabajo:** `feat/jwt-auth` (creada desde `develop` en `f2e443f`).
- **Último commit consolidado en `develop`:** `f2e443f` — *docs(agent): agregar AGENTS.md y memoria-agente.md en develop* (encima de `8b961f0` — *fix(web): mostrar mensajes claros en faltantes/ambiguedad y ajustar frontend*).
- **Flujo verificado:** salidas de stock, manejo de faltantes/ambigüedad con mensajes amigables en el chat (`@RestControllerAdvice` + lectura del cuerpo de error en el frontend) y descarga de Excel funcionando.

## Hitos recientes en `develop`
- `f2e443f` (2026-12-23): `docs(agent): agregar AGENTS.md y memoria-agente.md en develop`
- `8b961f0` (2026-12-23): `fix(web): mostrar mensajes claros en faltantes/ambiguedad y ajustar frontend`
- `65fc1db` (2026-12-22): `test(stock): probar bloqueo por id, orden de lineas y concurrencia`
- `b49e297` (2026-12-22): `fix(stock): bloquear producto con findByIdForUpdate y ordenar lineas para evitar deadlocks`
- `be740f6` (2026-12-22): `complementar clases de record para manejar ambiguedades e idenpotencia`
- `1a95f24` (2026-12-03): `security: ocultar credenciales y URLs sensibles, agregar plantilla de configuracion`
- `645de10` (2026-11-23): `feat: MVP control de stock industrial con Spring Boot, Spring AI, Ollama y PostgreSQL`

## Perfiles y funcionalidades planificadas
1. **Dos perfiles de usuario (JWT + Spring Security):**
   - **Operador / Pañolero:** consulta de stock, registros de entradas y salidas, generación/completado de remitos y gestión de ubicación/estado de herramientas.
   - **Solo consulta:** lectura de stock, movimientos, remitos y estado/ubicación de herramientas (`403 Forbidden` en endpoints de escritura y sin acciones de modificación en frontend).
2. **Completar remitos con entradas/salidas:** vincular movimientos de entrada o salida a un remito y consolidar su completado de forma atómica (respetando bloqueo por ID, orden de líneas e idempotencia).
3. **Ubicación e información de herramientas:** registrar y consultar estado de herramientas incluyendo al menos **fecha de retiro**, **obra**, **supervisor** y ubicación/devolución.

## Decisiones técnicas clave
- **Errores de dominio vs. error genérico del chat:** las excepciones de validación/estado (`400` / `409`) se devuelven con detalle claro desde el backend y el frontend extrae el mensaje del cuerpo en vez de mostrar únicamente el código HTTP genérico.
- **Concurrencia y bloqueos:** bloqueo por ID (`findByIdForUpdate`) y ordenamiento de líneas/productos para prevenir *deadlocks* en operaciones concurrentes.
- **Idempotencia y `record`:** uso de `record` para modelar ambigüedades e idempotencia, evitando duplicar movimientos o romper transacciones activas.
- **Agente y entorno local:** los archivos `AGENTS.md` (en la raíz del repo) y `docs/memoria-agente.md` se crean y actualizan como contexto persistente sin exigir que **Ollama** (`llama3.2`) actúe como agente pesado de edición de código en hardware local sin GPU dedicada.

## Próximos pasos en `feat/jwt-auth`
1. Configurar **Spring Security** + **JWT** con roles/claims para los perfiles de **operador** y **solo consulta**, conectando el token en el frontend (`jwtToken`).
2. Modelar y exponer el flujo de **completar remito** asociado a entradas/salidas.
3. Modelar y exponer el seguimiento de **herramientas** (**fecha de retiro**, **obra**, **supervisor**, ubicación/estado).

### Avance JWT y seguridad base (2026-12-23, rama `feat/jwt-auth`)
* **Estructura creada en `com.panol.demo.security`:** `Role` (`OPERATOR`, `VIEWER`), `JwtService`, `JwtAuthenticationFilter` y `SecurityConfig` (`STATELESS`, propiedades JWT configuradas en `application.properties` mediante variables de entorno).
* **Rutas públicas verificadas:** `/api/auth/**`, `/error` y webhooks entrantes (`/api/webhook/twilio/**`, `/api/webhook/whatsapp/**`) quedan permitidos sin exigir JWT de usuario; verificado `200 OK` en `/api/webhook/whatsapp` consultando stock en PostgreSQL y `403 Forbidden` en rutas privadas sin credencial.
* **Próximo paso acordado:** perfilar vistas por rol (`OPERATOR` vs. `VIEWER`) y construir la interfaz de login.
