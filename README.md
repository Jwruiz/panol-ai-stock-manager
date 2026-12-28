# 🛠️ Control de Stock Industrial por WhatsApp + IA Local (From Business to Code)

Sistema backend diseñado para eliminar la fricción operativa en pañoles y depósitos de PyMEs industriales. Permite registrar entradas, salidas y seguimiento de herramientas mediante mensajes en lenguaje natural (simulando un webhook de WhatsApp), procesados localmente con Inteligencia Artificial sin costos de APIs externas.

## 🚀 Arquitectura y Stack Tecnológico
* **Lenguaje & Framework:** Java (JDK 21 / JDK 27) / Spring Boot + Spring Security (JWT y roles)
* **Inteligencia Artificial:** Spring AI + Ollama (`llama3.2` ejecutado 100% local en CPU/RAM)
* **Base de Datos:** PostgreSQL 16
* **Infraestructura:** Docker & Docker Compose
* **Pruebas:** JUnit 5/6 + Mockito

## ⚙️ Flujo de Funcionamiento
1. **Recepción (`POST /api/webhook/whatsapp`):** Recibe el mensaje libre del operador en lenguaje natural (ej: *"Che, salieron 2 amoladoras Bosch para obra Cabildo, supervisor C. Reyes"* o *"Ingresaron 10 m de cinta aisladora"*).
2. **Extracción Estructurada:** Spring AI utiliza *Structured Outputs* para mapear el texto libre directamente a un `Java Record` (`SolicitudStockDTO`), validando campos obligatorios (`supervisor` y `obra destino` en `SALIDA`) y cantidades faltantes.
3. **Persistencia, Idempotencia y Rollback (`@Transactional`):** Actualiza el inventario en PostgreSQL bloqueando filas por ID ordenado (`findByIdForUpdate`) para evitar condiciones de carrera y respeta claves de idempotencia ante reenvíos. Si algún ítem solicitado supera el stock disponible, la transacción realiza un **rollback automático** evitando inconsistencias.
4. **Seguimiento de Herramientas (rama actual):** Enfocado en registrar retiros y devoluciones de herramientas con fecha de retiro, obra y supervisor responsable.
5. **Consulta (`GET /api/stock`):** Devuelve el estado actualizado del inventario en tiempo real.

## 🐳 Cómo levantar el entorno local

### 1. Levantar Ollama y descargar el modelo
```bash
docker run -d -v ollama:/root/.ollama -p 11434:11434 --name ollama ollama/ollama
docker exec ollama ollama pull llama3.2

docker run -d --name panol-postgres -e POSTGRES_DB=panol_db -e POSTGRES_USER=admin -e POSTGRES_PASSWORD=admin -p 5433:5432 postgres:16-alpine

./mvnw test
./mvnw spring-boot:run

curl -X POST http://localhost:8080/api/webhook/whatsapp \
  -H "Content-Type: application/json" \
  -d '{"mensaje": "Che, salieron 2 amoladoras Bosch para obra Cabildo, supervisor C. Reyes"}'

  curl http://localhost:8080/api/stock
