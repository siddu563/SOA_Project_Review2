package com.learnknow.assignment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learnknow.assignment.AssignmentServiceApplication.Assignment;
import com.learnknow.assignment.AssignmentServiceApplication.AssignmentRequest;
import com.learnknow.assignment.AssignmentServiceApplication.SubmitRequest;
import com.learnknow.assignment.client.AccessVerificationClient;
import com.learnknow.assignment.client.AiEvaluationClient;
import com.learnknow.assignment.client.AiEvaluationClient.AiEvalResult;
import com.learnknow.assignment.exception.EnrollmentRequiredException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class AssignmentServiceTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AssignmentRepository assignmentRepository;

    @Autowired
    private SubmissionRepository submissionRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AccessVerificationClient accessClient;

    @MockitoBean
    private AiEvaluationClient aiEvaluationClient;

    @BeforeEach
    void setUp() {
        submissionRepository.deleteAll();
        assignmentRepository.deleteAll();
        when(aiEvaluationClient.evaluate(anyLong(), any(), any()))
                .thenReturn(new AiEvalResult(90, true, "SUBMITTED", "Evaluated cleanly"));
    }

    @Test
    void testCreateAssignmentSuccess() throws Exception {
        AssignmentRequest req = new AssignmentRequest(10L, "Binary Search Tree", "Implement insert and search in Java", LocalDateTime.now().plusDays(5));

        MvcResult result = mockMvc.perform(post("/api/assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.title", is("Binary Search Tree")))
                .andExpect(jsonPath("$.courseId", is(10)))
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(body.get("title").asText()).isEqualTo("Binary Search Tree");
        assertThat(body.get("courseId").asLong()).isEqualTo(10L);
        assertThat(body.hasNonNull("dueDate")).isTrue();
    }

    @Test
    void testCreateAssignmentBlankTitleReturnsBadRequest() throws Exception {
        AssignmentRequest req = new AssignmentRequest(10L, "", "Desc", null);

        mockMvc.perform(post("/api/assignments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.details", notNullValue()));
    }

    @Test
    void testGetAssignmentById() throws Exception {
        Assignment a = new Assignment();
        a.courseId = 1L; a.title = "REST Controller"; a.description = "Create a controller";
        Assignment saved = assignmentRepository.save(a);

        mockMvc.perform(get("/api/assignments/" + saved.id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(saved.id.intValue())))
                .andExpect(jsonPath("$.title", is("REST Controller")));
    }

    @Test
    void testGetNonExistentAssignmentReturns404() throws Exception {
        mockMvc.perform(get("/api/assignments/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.error", is("Not Found")));
    }

    @Test
    void testSubmitAssignmentSuccess() throws Exception {
        Assignment a = new Assignment();
        a.courseId = 1L; a.title = "Hello World";
        Assignment saved = assignmentRepository.save(a);

        SubmitRequest subReq = new SubmitRequest(1L, "System.out.println(\"Hello World!\");");

        mockMvc.perform(post("/api/assignments/" + saved.id + "/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(subReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.assignmentId", is(saved.id.intValue())))
                .andExpect(jsonPath("$.userId", is(1)))
                .andExpect(jsonPath("$.status", is("SUBMITTED")))
                .andExpect(jsonPath("$.code", containsString("Hello World")));
    }

    @Test
    void testSubmitWhenNotEnrolledReturns403Contract() throws Exception {
        Assignment a = new Assignment();
        a.courseId = 55L; a.title = "Protected Lab";
        Assignment saved = assignmentRepository.save(a);

        doThrow(new EnrollmentRequiredException("User 99 must be enrolled in course 55 before submitting"))
                .when(accessClient).verifyEnrolled(99L, 55L);

        SubmitRequest subReq = new SubmitRequest(99L, "System.out.println(\"Unenrolled\");");
        MvcResult result = mockMvc.perform(post("/api/assignments/" + saved.id + "/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(subReq)))
                .andExpect(status().isForbidden())
                .andReturn();

        JsonNode err = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(err.get("status").asInt()).isEqualTo(403);
        assertThat(err.get("error").asText()).isEqualTo("Forbidden");
        assertThat(err.get("message").asText()).contains("enrolled");
        assertThat(err.hasNonNull("timestamp")).isTrue();
    }

    @Test
    void testAccessVerificationClientHttpContract() {
        RestTemplate rawRestTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.createServer(rawRestTemplate);
        AccessVerificationClient client = new AccessVerificationClient(rawRestTemplate);

        server.expect(requestTo("http://ACCESS-SERVICE/api/access/check/1/10"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"userId\":1,\"courseId\":10,\"enrolled\":true,\"status\":\"ACTIVE\"}", MediaType.APPLICATION_JSON));

        client.verifyEnrolled(1L, 10L);
        server.verify();

        server.reset();
        server.expect(requestTo("http://ACCESS-SERVICE/api/access/check/2/10"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"userId\":2,\"courseId\":10,\"enrolled\":false,\"status\":\"NOT_ENROLLED\"}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.verifyEnrolled(2L, 10L))
                .isInstanceOf(EnrollmentRequiredException.class)
                .hasMessageContaining("enrolled");
        server.verify();
    }

    @Test
    void testSubmitNonExistentAssignmentReturns404() throws Exception {
        SubmitRequest subReq = new SubmitRequest(1L, "some code");

        mockMvc.perform(post("/api/assignments/88888/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(subReq)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    void testGetSubmissionByUserAndAssignment() throws Exception {
        Assignment a = new Assignment();
        a.courseId = 1L; a.title = "Algorithm Design";
        Assignment saved = assignmentRepository.save(a);

        SubmitRequest subReq = new SubmitRequest(7L, "public int sum(int a, int b) { return a + b; }");
        mockMvc.perform(post("/api/assignments/" + saved.id + "/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(subReq)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/assignments/" + saved.id + "/submissions/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId", is(7)))
                .andExpect(jsonPath("$.status", is("SUBMITTED")))
                .andExpect(jsonPath("$.code", containsString("return a + b;")));
    }

    @Test
    void testGetAllUpdateAndDeleteAssignment() throws Exception {
        Assignment a = new Assignment();
        a.courseId = 2L; a.title = "Lab 1"; a.description = "Initial";
        Assignment saved = assignmentRepository.save(a);

        mockMvc.perform(get("/api/assignments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        AssignmentRequest update = new AssignmentRequest(2L, "Lab 1 Updated", "Updated desc", LocalDateTime.now().plusDays(10));
        mockMvc.perform(put("/api/assignments/" + saved.id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Lab 1 Updated")));

        mockMvc.perform(delete("/api/assignments/" + saved.id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/assignments/" + saved.id))
                .andExpect(status().isNotFound());
    }

    @Test
    void testSubmitWithAiAutoGradingSetsGradedScoreAndFeedback() throws Exception {
        Assignment a = new Assignment();
        a.courseId = 3L; a.title = "Auto Graded Lab";
        Assignment saved = assignmentRepository.save(a);

        when(aiEvaluationClient.evaluate(anyLong(), any(), any()))
                .thenReturn(new AiEvalResult(95, true, "GRADED", "Well-structured solution"));

        SubmitRequest subReq = new SubmitRequest(4L, "public class Main { public static void main(String[] a) { System.out.println(1); } }");
        mockMvc.perform(post("/api/assignments/" + saved.id + "/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(subReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("GRADED")))
                .andExpect(jsonPath("$.score", is(95)))
                .andExpect(jsonPath("$.feedback", is("Well-structured solution")));
    }

    @Test
    void testAiEvaluationClientHttpContract() {
        RestTemplate rawRestTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.createServer(rawRestTemplate);
        AiEvaluationClient client = new AiEvaluationClient(rawRestTemplate);

        server.expect(requestTo("http://AI-SERVICE/api/ai/evaluate"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"score\":85,\"passed\":true,\"status\":\"GRADED\",\"feedback\":\"Good\"}", MediaType.APPLICATION_JSON));

        AiEvalResult res = client.evaluate(1L, "Lab 1", "class A {}");
        assertThat(res.score()).isEqualTo(85);
        assertThat(res.status()).isEqualTo("GRADED");
        server.verify();
    }
}
