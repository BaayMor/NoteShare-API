package com.baaymor.noteshare;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "noteshare.api-key=test-key")
@AutoConfigureMockMvc
class NoteControllerTest {

    private static final String API_KEY = "X-API-Key";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void createThenReadNote() throws Exception {
        String body = """
                {"content": "un secret de test", "ttlMinutes": 5}
                """;

        String response = mockMvc.perform(post("/api/notes")
                        .header(API_KEY, "test-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode json = objectMapper.readTree(response);
        String id = json.get("id").asText();

        mockMvc.perform(get("/api/notes/{id}", id).header(API_KEY, "test-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("un secret de test"));
    }

    @Test
    void requestWithoutApiKeyIsRejected() throws Exception {
        mockMvc.perform(get("/api/notes/inconnu"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void readUnknownNoteReturns404() throws Exception {
        mockMvc.perform(get("/api/notes/inconnu").header(API_KEY, "test-key"))
                .andExpect(status().isNotFound());
    }

    @Test
    void createWithBlankContentIsRejected() throws Exception {
        mockMvc.perform(post("/api/notes")
                        .header(API_KEY, "test-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"  \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteThenReadReturns404() throws Exception {
        String response = mockMvc.perform(post("/api/notes")
                        .header(API_KEY, "test-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"a supprimer\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String id = objectMapper.readTree(response).get("id").asText();

        mockMvc.perform(delete("/api/notes/{id}", id).header(API_KEY, "test-key"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/notes/{id}", id).header(API_KEY, "test-key"))
                .andExpect(status().isNotFound());
    }
}
