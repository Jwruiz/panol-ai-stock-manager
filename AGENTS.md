# AGENTS.md — Pañol Central (`panol-ai-stock-manager`)

## Propósito del proyecto
Sistema de control de stock industrial con lenguaje natural, **Java**, **Spring Boot**, **Spring AI**, **PostgreSQL** y **Ollama** (`llama3.2`), con interfaz web y exportación a Excel.

## Comandos clave
- Compilar y correr tests: `./mvnw test`
- Limpiar y correr tests: `./mvnw clean test`
- Ver estado de Git: `git status` y `git log -n 6 --oneline`

## Reglas de arquitectura y negocio (no romper)
1. **Idempotencia:** los envíos con clave de idempotencia deben manejarse de forma segura sin duplicar movimientos ni dejar transacciones rotas (usar `TransactionTemplate` cuando corresponda).
2. **Concurrencia y stock:** al descontar/actualizar stock, bloquear registros de forma segura (por ejemplo con bloqueo pesimista por ID) y ordenar líneas/operaciones para evitar *deadlocks*.
3. **Ambigüedades y faltantes:** respetar los `record` de ambigüedad/solicitud y devolver mensajes claros y accionables cuando falten datos, haya ambigüedad o la cantidad sea inválida.
4. **Manejo de errores (`@RestControllerAdvice`):** mapear excepciones de dominio/validación a estados HTTP coherentes (`400` / `409`) con mensajes claros en el cuerpo, y asegurar que el frontend muestre ese detalle en lugar de un error genérico.
5. **Seguridad y configuración:** nunca hardcodear secretos, contraseñas ni URLs sensibles; usar variables de entorno / plantillas de configuración.

## Límites y guardrails
- No hacer cambios destructivos en base de datos ni borrar migraciones/archivos existentes sin confirmar.
- No ejecutar `git push --force` ni reescribir historial público en ramas compartidas.
- Mantener los cambios acotados a la tarea pedida y verificar con `./mvnw test` antes de dar por cerrado un cambio.

## Ramas y commits
- Trabajar en ramas dedicadas (por ejemplo `feat/jwt-auth`) y consolidar en `develop` cuando esté probado.
- Usar mensajes de commit claros y descriptivos (por ejemplo `fix(web): ...`, `test(stock): ...`, `feat(auth): ...`).

## Memoria del proyecto
- El estado actual, decisiones clave y bitácora de avances se registran en `docs/memoria-agente.md`.
