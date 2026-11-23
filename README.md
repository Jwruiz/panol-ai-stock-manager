# 🛠️ Control de Stock Industrial por WhatsApp + IA Local (From Business to Code)

Sistema backend diseñado para eliminar la fricción operativa en pañoles y depósitos de PyMEs industriales. Permite registrar entradas y salidas de herramientas mediante mensajes en lenguaje natural (simulando un webhook de WhatsApp), procesados localmente con Inteligencia Artificial sin costos de APIs externas.

## 🚀 Arquitectura y Stack Tecnológico
* **Lenguaje & Framework:** Java 17 / Spring Boot
* **Inteligencia Artificial:** Spring AI + Ollama (`llama3.2` ejecutado 100% local en CPU/RAM)
* **Base de Datos:** PostgreSQL 16
* **Infraestructura:** Docker & Docker Compose

## ⚙️ Flujo de Funcionamiento
1. **Recepción (`POST /api/webhook/whatsapp`):** Recibe el mensaje libre del operador (ej: *"Che, salieron 2 amoladoras Bosch y 5 cajas de tornillos para la cuadrilla de Pedro"*).
2. **Extracción Estructurada:** Spring AI utiliza *Structured Outputs* para mapear el texto libre directamente a un `Java Record` (`SolicitudStockDTO`).
3. **Persistencia y Rollback (`@Transactional`):** Actualiza el inventario en PostgreSQL. Si algún ítem solicitado supera el stock disponible, la transacción realiza un **rollback automático** evitando inconsistencias.
4. **Consulta (`GET /api/stock`):** Devuelve el estado actualizado del inventario en tiempo real.

## 🐳 Cómo levantar el entorno local

### 1. Levantar Ollama y descargar el modelo
```bash
docker run -d -v ollama:/root/.ollama -p 11434:11434 --name ollama ollama/ollama
docker exec ollama ollama pull llama3.2
```

### 2. Levantar PostgreSQL
```bash
docker run -d --name panol-postgres -e POSTGRES_DB=panol_db -e POSTGRES_USER=admin -e POSTGRES_PASSWORD=admin -p 5433:5432 postgres:16-alpine
```

### 3. Ejecutar la aplicación Spring Boot
```bash
./mvnw spring-boot:run
```

## 🧪 Ejemplos de Prueba (`curl`)

**Registrar salida de stock:**
```bash
curl -X POST http://localhost:8080/api/webhook/whatsapp \
  -H "Content-Type: application/json" \
  -d '{"mensaje": "Che, salieron 2 amoladoras Bosch y 5 cajas de tornillos para la cuadrilla de Pedro"}'
```

**Consultar inventario:**
```bash
curl http://localhost:8080/api/stock
```
