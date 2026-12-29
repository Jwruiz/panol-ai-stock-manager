# Memoria del proyecto — Pañol Central (`panol-ai-stock-manager`)

## Estado actual
- Esta rama hereda la integración de `develop` en `487f518`: JWT, roles `OPERATOR`/`VIEWER`, respuestas claras, idempotencia y concurrencia.
- La rama está dedicada al seguimiento de herramientas, aún no implementado; los remitos siguen como trabajo futuro.
- La suite de 10 pruebas pasó en el commit base `487f518` de `develop`, con PostgreSQL 16 de prueba y `APP_JWT_SECRET` temporal.

## Hitos previos en `develop`
- `8b961f0`: mensajes claros de faltantes/ambigüedades en el chat y ajustes del frontend.
- `65fc1db`: pruebas de bloqueo por ID, orden de líneas y concurrencia.
- `b49e297`: bloqueo de producto mediante `findByIdForUpdate` y orden de líneas para reducir *deadlocks*.
- `be740f6`: uso de `record` para modelar ambigüedades e idempotencia.
- `1a95f24`: ocultamiento de credenciales/URLs sensibles y plantilla de configuración.
- `645de10`: MVP de control de stock con Spring Boot, Spring AI, Ollama y PostgreSQL.

## Funcionalidad integrada
- **Respuestas claras:** errores de validación y estado (`400` / `409`) informan el motivo al chat; el frontend muestra el detalle en vez de un error HTTP genérico.
- **Idempotencia y concurrencia:** claves idempotentes evitan duplicar movimientos; los productos se bloquean por ID y las líneas se ordenan para reducir el riesgo de *deadlocks*.
- **Validación de salidas:** `SALIDA` requiere supervisor (`responsable`) y obra destino (`destino`); `ENTRADA` no se bloquea si faltan esos datos.
- **Validación de cantidades:** la cantidad faltante se informa explícitamente y los valores menores o iguales a cero se rechazan.
- **Resguardo ante fallos de Ollama:** errores de conversión o JSON truncado se manejan con un mensaje controlado.
- **Seguridad:** autenticación stateless con JWT; roles `OPERATOR` y `VIEWER`; `SecurityConfig` restringe las rutas de escritura al operador. `AuthController` autentica contra usuarios configurados externamente.
- **Configuración obligatoria:** `app.jwt.secret` debe proporcionarse mediante `APP_JWT_SECRET`; no se guarda una clave real en el repositorio. Los usuarios/contraseñas de operador y visor también deben configurarse fuera de Git.
- Las pruebas unitarias de servicio cubren idempotencia, orden de bloqueo (`findByIdForUpdate`), consolidación, concurrencia y `ChatClient` simulado.

## Alcance de herramientas
- Registrar retiros con fecha, obra/destino y supervisor/responsable, diferenciándolos de los movimientos de materiales consumibles.
- Soportar devoluciones/reingresos y consultas del estado actual por obra o supervisor.
- Mantener consistencia transaccional e idempotencia; aplicar permisos de acuerdo con los roles.

## Pruebas ejecutadas (2026-12-29)
- Suite completa en `develop` antes de integrar JWT: 6 pruebas, todas aprobadas.
- Suite completa en `feat/jwt-auth`: 10 pruebas, todas aprobadas con PostgreSQL 16 de prueba y `APP_JWT_SECRET` temporal.
- Suite completa tras integrar JWT en este `develop`: 10 pruebas, todas aprobadas (1 de contexto y 9 de servicio), con PostgreSQL 16 de prueba y `APP_JWT_SECRET` temporal.
- El test de concurrencia actual usa repositorios simulados; no verifica los bloqueos reales de PostgreSQL.
- No hay tests automatizados específicos de login, emisión/validación de JWT o autorización por rol. La prueba de contexto confirma que la aplicación inicia con la configuración requerida, no que todos los permisos se comporten correctamente.

## Entorno de pruebas usado
- PostgreSQL 16 aislado en Docker, base `panol_test`, expuesto localmente en el puerto `5433`.
- `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD` se configuraron en la sesión de terminal, no en archivos versionados.
- Para JWT, `APP_JWT_SECRET` se generó temporalmente en esa misma sesión; nunca se guardó ni se publicó.

## Siguientes pasos
1. Implementar registro y consulta de herramientas, incluyendo fecha de retiro, obra, supervisor, ubicación y devolución, con permisos acordes a los roles.
2. Agregar pruebas de persistencia, validaciones y autorización para esos flujos; considerar pruebas de integración para bloqueos reales de PostgreSQL.
3. Al completar esta funcionalidad, compartirla con `feat/remitos` antes de desarrollar ese flujo y documentar los cambios y pruebas en ambas memorias.
