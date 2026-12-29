# Memoria del proyecto — Pañol Central (`panol-ai-stock-manager`)

## Estado actual
- `main` conserva el MVP sin autenticación JWT, roles, remitos ni seguimiento de herramientas.
- `develop` integra las mejoras de respuestas amigables, idempotencia y concurrencia, además de la rama `feat/jwt-auth`.
- `feat/jwt-auth` se creó desde `develop` en `f2e443f`. Las ramas remotas `feat/herramientas` y `feat/remitos` estaban en `4b25f5f`; ambas ramas locales se actualizaron a `487f518` y sus memorias se ajustaron después.
- La integración y las actualizaciones de ramas son locales; no se hizo push a `origin`.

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
- **Validación de ingresos:** se requiere nombre del supervisor y obra destino cuando falta esa información, antes de persistir el movimiento.
- **Seguridad:** autenticación stateless con JWT; roles `OPERATOR` y `VIEWER`; `SecurityConfig` restringe las rutas de escritura al operador. `AuthController` autentica contra usuarios configurados externamente.
- **Configuración obligatoria:** `app.jwt.secret` debe proporcionarse mediante `APP_JWT_SECRET`; no se guarda una clave real en el repositorio. Los usuarios/contraseñas de operador y visor también deben configurarse fuera de Git.
- Remitos y seguimiento de herramientas siguen siendo trabajo futuro; todavía no son funcionalidades implementadas en estas referencias.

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
1. Agregar pruebas automatizadas de login y autorización `OPERATOR`/`VIEWER`, además de pruebas de integración que ejerciten bloqueos reales si se necesita validar concurrencia de PostgreSQL.
2. Implementar y probar el seguimiento de herramientas en `feat/herramientas`; luego compartir ese trabajo con `feat/remitos`.
3. Implementar el flujo de remitos de forma atómica y documentar el comportamiento y las pruebas en cada rama.
