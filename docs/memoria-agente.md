# Memoria del Agente — Pañol Central (`panol-ai-stock-manager`)

## Estado actual del proyecto
- **Rama activa de trabajo:** `feat/jwt-auth` (creada desde `develop` en `f2e443f`).
- **Último commit consolidado en `develop`:** `f2e443f` — *docs(agent): agregar AGENTS.md y memoria-agente.md en develop* (encima de `8b961f0` — *fix(web): mostrar mensajes claros en faltantes/ambiguedad y ajustar frontend*).
- **Último avance en `feat/jwt-auth` (2026-12-28):** incorporación de `AuthController.java`, `auth-client.js`, `roles.css`, `index.html`, `pom.xml` y ajustes en `JwtAuthenticationFilter.java` y `SecurityConfig.java` para autenticación JWT, interfaz de acceso y diferenciación visual/funcional por roles.
- **Flujo verificado previamente:** salidas de stock, manejo de faltantes/ambigüedad con mensajes amigables en el chat (`@RestControllerAdvice` + lectura del cuerpo de error en el frontend) y descarga de Excel funcionando.

## Hitos recientes
- `feat/jwt-auth` (2026-12-28): controlador de autenticación (`AuthController`), cliente web (`auth-client.js`), estilos e interfaz de roles (`roles.css`, `index.html`) y dependencias/seguridad (`pom.xml`, `JwtAuthenticationFilter`, `SecurityConfig`).
- `feat/jwt-auth` (2026-12-23): seguridad base stateless con JWT (`Role`, `JwtService`, `JwtAuthenticationFilter`, `SecurityConfig`) y rutas públicas verificadas (`/api/auth/**`, `/error`, `/api/webhook/twilio/**`, `/api/webhook/whatsapp/**`).
- `f2e443f` (2026-12-23): `docs(agent): agregar AGENTS.md y memoria-agente.md en develop`
- `8b961f0` (2026-12-23): `fix(web): mostrar mensajes claros en faltantes/ambiguedad y ajustar frontend`
- `65fc1db` (2026-12-22): `test(stock): probar bloqueo por id, orden de lineas y concurrencia`
- `b49e297` (2026-12-22): `fix(stock): bloquear producto con findByIdForUpdate y ordenar lineas para evitar deadlocks`
- `be740f6` (2026-12-22): `complementar clases de record para manejar ambiguedades e idenpotencia`
- `1a95f24` (2026-12-03): `security: ocultar credenciales y URLs sensibles, agregar plantilla de configuracion`
- `645de10` (2026-11-23): `feat: MVP control de stock industrial con Spring Boot, Spring AI, Ollama y PostgreSQL`

## Perfiles y funcionalidades planificadas (en ramas separadas tras cerrar JWT)
1. **Dos perfiles de usuario (JWT + Spring Security — en curso en `feat/jwt-auth`):**
   - **Operador / Pañolero (`OPERATOR`):** consulta de stock, registros de entradas y salidas, generación/completado de remitos y gestión de ubicación/estado de herramientas.
   - **Solo consulta (`VIEWER`):** lectura de stock, movimientos, remitos y estado/ubicación de herramientas (`403 Forbidden` en endpoints de escritura y sin acciones de modificación en frontend).
2. **Completar remitos con entradas/salidas (rama dedicada posterior):** vincular movimientos de entrada o salida a un remito y consolidar su completado de forma atómica (respetando bloqueo por ID, orden de líneas e idempotencia).
3. **Ubicación e información de herramientas (rama dedicada posterior):** registrar y consultar estado de herramientas incluyendo al menos **fecha de retiro**, **obra**, **supervisor** y ubicación/devolución.

## Decisiones técnicas clave
- **Seguridad stateless con JWT y roles:** `Role` (`OPERATOR`, `VIEWER`), `JwtService`, `JwtAuthenticationFilter`, `SecurityConfig` (`STATELESS`) y `AuthController` junto con manejo de token y vistas por rol en frontend (`auth-client.js`, `roles.css`, `index.html`).
- **Rutas públicas vs. protegidas:** `/api/auth/**`, `/error` y webhooks entrantes (`/api/webhook/twilio/**`, `/api/webhook/whatsapp/**`) habilitados sin JWT de usuario; verificado `200 OK` en `/api/webhook/whatsapp` consultando PostgreSQL y `403 Forbidden` en rutas privadas sin credencial.
- **Errores de dominio vs. error genérico del chat:** las excepciones de validación/estado (`400` / `409`) se devuelven con detalle claro desde el backend y el frontend extrae el mensaje del cuerpo en vez de mostrar únicamente el código HTTP genérico.
- **Concurrencia y bloqueos:** bloqueo por ID (`findByIdForUpdate`) y ordenamiento de líneas/productos para prevenir *deadlocks* en operaciones concurrentes.
- **Idempotencia y `record`:** uso de `record` para modelar ambigüedades e idempotencia, evitando duplicar movimientos o romper transacciones activas.
- **Agente y entorno local:** los archivos `AGENTS.md` (en la raíz del repo) y `docs/memoria-agente.md` se crean y actualizan como contexto persistente sin exigir que **Ollama** (`llama3.2`) actúe como agente pesado de edición de código en hardware local sin GPU dedicada.

## Próximos pasos
1. Cerrar y probar el flujo de autenticación JWT, login y autorización por roles (`OPERATOR` vs. `VIEWER`) en `feat/jwt-auth` e integrarlo a `develop`.
2. Abrir una rama dedicada para el flujo de **completar remito** asociado a entradas/salidas.
3. Abrir una rama dedicada para el seguimiento de **herramientas** (**fecha de retiro**, **obra**, **supervisor**, ubicación/estado).