package com.learnknow.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learnknow.ai.AiServiceApplication.AskRequest;
import com.learnknow.ai.AiServiceApplication.EvaluateCodeRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class AiServiceTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InteractionRepository repository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    void testAskNullPointerExceptionQuestion() throws Exception {
        AskRequest req = new AskRequest(1L, "What causes a NullPointerException in Java?");

        mockMvc.perform(post("/api/ai/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.question", is("What causes a NullPointerException in Java?")))
                .andExpect(jsonPath("$.response", containsString("NullPointerException")))
                .andExpect(jsonPath("$.timestamp", notNullValue()));
    }

    @Test
    void testAskRecursionQuestion() throws Exception {
        AskRequest req = new AskRequest(2L, "How does recursion work?");

        mockMvc.perform(post("/api/ai/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.response", containsString("base case")));
    }

    @Test
    void testAskRestApiQuestion() throws Exception {
        AskRequest req = new AskRequest(3L, "What is REST API design?");

        mockMvc.perform(post("/api/ai/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.response", containsString("HTTP")));
    }

    @Test
    void testAskGenericQuestion() throws Exception {
        AskRequest req = new AskRequest(4L, "How to debug my loop?");

        mockMvc.perform(post("/api/ai/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.response", notNullValue()));
    }

    @Test
    void testAskBlankQuestionReturnsBadRequest() throws Exception {
        AskRequest req = new AskRequest(1L, "   ");

        mockMvc.perform(post("/api/ai/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.details", notNullValue()));
    }

    @Test
    void testAskNullUserIdReturnsBadRequest() throws Exception {
        AskRequest req = new AskRequest(null, "Valid question");

        mockMvc.perform(post("/api/ai/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    void testGetAndDeleteAiHistory() throws Exception {
        AskRequest req = new AskRequest(99L, "What is recursion?");
        String resp = mockMvc.perform(post("/api/ai/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Long id = objectMapper.readTree(resp).get("id").asLong();

        mockMvc.perform(get("/api/ai/history/99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        assertThat(repository.findByUserIdOrderByTimestampDesc(99L)).hasSize(1);

        mockMvc.perform(delete("/api/ai/history/" + id))
                .andExpect(status().isNoContent());

        assertThat(repository.findByUserIdOrderByTimestampDesc(99L)).isEmpty();
    }

    @Test
    void testEvaluateCodeReturnsScoreAndFeedback() throws Exception {
        EvaluateCodeRequest req = new EvaluateCodeRequest(
                10L,
                "Lab 1",
                "public class Solution { public static void main(String[] args) { System.out.println(\"Hello\"); } }"
        );

        mockMvc.perform(post("/api/ai/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score", greaterThanOrEqualTo(80)))
                .andExpect(jsonPath("$.passed", is(true)))
                .andExpect(jsonPath("$.status", is("GRADED")))
                .andExpect(jsonPath("$.feedback", not(emptyString())));
    }

    @Test
    void testGetSupportedAiTopics() throws Exception {
        mockMvc.perform(get("/api/ai/topics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$", hasItem("Code Auto-Evaluation")));
    }
}
