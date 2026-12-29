# Control de stock de pañol

MVP para registrar entradas y salidas de materiales en un pañol. Un chat web y endpoints HTTP reciben mensajes en lenguaje natural; Spring AI y Ollama interpretan la operación, y la aplicación actualiza el inventario y guarda los movimientos en PostgreSQL. También permite consultar el stock y descargar un reporte Excel.

## Alcance y tecnologías

- Java 17 y Spring Boot.
- Spring AI con Ollama; el modelo configurado en el ejemplo es `llama3.2`.
- PostgreSQL para productos y movimientos.
- Interfaz web servida por la aplicación, API de chat e inventario, e informe Excel.

El MVP de `main` no incluye autenticación JWT ni roles, remitos o seguimiento de herramientas.

La evolución y las decisiones se documentan en `docs/memoria-agente.md` dentro de cada rama. `feat/jwt-auth` parte de `develop`; las ramas de herramientas y remitos continúan desde JWT. JWT no se integró en `develop` y estas funcionalidades no forman parte de `main`. Este README describe únicamente el MVP de `main`.

## Requisitos

- JDK 17.
- PostgreSQL accesible desde la aplicación.
- Ollama instalado y en ejecución, con el modelo `llama3.2` disponible.

Se incluye el wrapper de Maven (`mvnw.cmd`), por lo que no hace falta instalar Maven por separado.

## Configuración y ejecución

1. Copiá la configuración de ejemplo y ajustá la conexión a PostgreSQL y Ollama para que coincidan con los servicios de tu entorno:

   ```powershell
   Copy-Item src\main\resources\application.properties.example src\main\resources\application.properties
   ```

   Revisá `spring.datasource.*` y `spring.ai.ollama.*` en `application.properties.example`. La base de datos debe existir; el repositorio no incluye una configuración de Docker Compose para levantarla.

   Usá los valores del archivo de ejemplo solo como referencia: configurá los datos de tu entorno y no subas credenciales reales al repositorio.

2. Instalá/iniciá Ollama y descargá el modelo indicado en la configuración:

   ```powershell
   ollama pull llama3.2
   ```

3. Desde la raíz del repositorio, iniciá la aplicación:

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

## Uso

- Interfaz web: <http://localhost:8080>
- `POST /api/chat` y `POST /api/webhook/whatsapp`: procesan un mensaje JSON con la propiedad `mensaje`.
- `GET /api/stock`: devuelve los productos y el stock actual.
- `GET /api/inventario/excel`: descarga el reporte de stock y movimientos.

Ejemplo en PowerShell:

```powershell
$body = '{"mensaje":"Ingreso de 10 cintas aisladoras"}'
curl.exe -X POST http://localhost:8080/api/chat -H "Content-Type: application/json" -d $body
curl.exe http://localhost:8080/api/stock
```
