package com.panol.demo.controller;

import com.panol.demo.security.JwtService;
import com.panol.demo.security.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class HerramientaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @Test
    void viewerPuedeConsultarHistorialPeroNoRegistrarNiMoverActivos() throws Exception {
        String viewerToken = token("viewer", Role.VIEWER);
        String operatorToken = token("operator", Role.OPERATOR);
        String code = "IT-" + UUID.randomUUID().toString().substring(0, 8);

        JsonNode created = crearHerramienta(operatorToken, code);
        long id = created.get("id").asLong();

        mockMvc.perform(get("/api/herramientas/" + id + "/historial")
                        .header("Authorization", bearer(viewerToken)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/herramientas")
                        .header("Authorization", bearer(viewerToken))
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(altaBody(code + "-VIEWER")))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/herramientas/" + id + "/asignaciones")
                        .header("Authorization", bearer(viewerToken))
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"servicio":"Servicio A","ubicacion":"Obra A","supervisor":"Supervisor A"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/herramientas/" + id + "/devoluciones")
                        .header("Authorization", bearer(viewerToken))
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ubicacion":"Pañol central","responsableMovimiento":"Supervisor A"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void operadorPuedeRegistrarAsignarDevolverYConsultarHistorial() throws Exception {
        String operatorToken = token("operator", Role.OPERATOR);
        String code = "IT-" + UUID.randomUUID().toString().substring(0, 8);
        JsonNode created = crearHerramienta(operatorToken, code);
        long id = created.get("id").asLong();

        MvcResult assignmentResult = mockMvc.perform(post("/api/herramientas/" + id + "/asignaciones")
                        .header("Authorization", bearer(operatorToken))
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"servicio":"Servicio Norte","ubicacion":"Obra A","supervisor":"Lucía Díaz"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode assignment = objectMapper.readTree(assignmentResult.getResponse().getContentAsString());
        assertEquals("ASIGNACION", assignment.get("tipo").asText());

        mockMvc.perform(post("/api/herramientas/" + id + "/devoluciones")
                        .header("Authorization", bearer(operatorToken))
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ubicacion":"Pañol central","responsableMovimiento":"Lucía Díaz"}
                                """))
                .andExpect(status().isCreated());

        MvcResult historyResult = mockMvc.perform(get("/api/herramientas/" + id + "/historial")
                        .header("Authorization", bearer(token("viewer", Role.VIEWER))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode history = objectMapper.readTree(historyResult.getResponse().getContentAsString());
        assertEquals(3, history.size());
        assertEquals("DEVOLUCION", history.get(0).get("tipo").asText());
        assertEquals("ASIGNACION", history.get(1).get("tipo").asText());
        assertEquals("ALTA", history.get(2).get("tipo").asText());
        assertEquals("Lucía Díaz", history.get(1).get("supervisor").asText());
        assertTrue(history.get(1).get("ubicacion").asText().contains("Obra A"));
    }

    private JsonNode crearHerramienta(String token, String code) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/herramientas")
                        .header("Authorization", bearer(token))
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(altaBody(code)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String altaBody(String code) {
        return """
                {
                  "codigoControl":"%s",
                  "descripcion":"Taladro de prueba",
                  "marca":"Marca demo",
                  "modelo":"Modelo 10",
                  "ubicacionInicial":"Pañol central"
                }
                """.formatted(code);
    }

    private String token(String username, Role role) {
        return jwtService.generateToken(username, role);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
