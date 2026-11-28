package com.learnknow.access;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learnknow.access.AccessServiceApplication.EnrollRequest;
import com.learnknow.access.client.CourseVerificationClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.client.RestTemplate;

import java.util.NoSuchElementException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class AccessServiceTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EnrollmentRepository repository;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CourseVerificationClient courseClient;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    void testEnrollUserSuccess() throws Exception {
        EnrollRequest req = new EnrollRequest(1L, 100L);

        MvcResult result = mockMvc.perform(post("/api/access/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.userId", is(1)))
                .andExpect(jsonPath("$.courseId", is(100)))
                .andExpect(jsonPath("$.status", is("ACTIVE")))
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(body.get("userId").asLong()).isEqualTo(1L);
        assertThat(body.get("courseId").asLong()).isEqualTo(100L);
        assertThat(body.get("status").asText()).isEqualTo("ACTIVE");
        assertThat(body.hasNonNull("enrolledAt")).isTrue();
    }

    @Test
    void testEnrollMissingCourseReturns404Contract() throws Exception {
        doThrow(new NoSuchElementException("Course not found with id: 999"))
                .when(courseClient).verifyCourseExists(999L);

        EnrollRequest req = new EnrollRequest(1L, 999L);
        MvcResult result = mockMvc.perform(post("/api/access/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound())
                .andReturn();

        JsonNode err = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(err.get("status").asInt()).isEqualTo(404);
        assertThat(err.get("error").asText()).isEqualTo("Not Found");
        assertThat(err.get("message").asText()).contains("999");
        assertThat(err.get("path").asText()).isEqualTo("/api/access/enroll");
        assertThat(err.hasNonNull("timestamp")).isTrue();
    }

    @Test
    void testCourseVerificationClientHttpContract() {
        RestTemplate rawRestTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.createServer(rawRestTemplate);
        CourseVerificationClient client = new CourseVerificationClient(rawRestTemplate);

        server.expect(requestTo("http://COURSE-SERVICE/api/courses/10"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"id\":10,\"title\":\"Java\"}", MediaType.APPLICATION_JSON));

        client.verifyCourseExists(10L);
        server.verify();

        server.reset();
        server.expect(requestTo("http://COURSE-SERVICE/api/courses/404"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> client.verifyCourseExists(404L))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("404");
        server.verify();
    }

    @Test
    void testEnrollNullUserReturnsBadRequest() throws Exception {
        EnrollRequest req = new EnrollRequest(null, 100L);

        mockMvc.perform(post("/api/access/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.details", notNullValue()));
    }

    @Test
    void testCheckEnrollmentWhenEnrolled() throws Exception {
        EnrollRequest req = new EnrollRequest(2L, 200L);
        mockMvc.perform(post("/api/access/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/access/check/2/200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId", is(2)))
                .andExpect(jsonPath("$.courseId", is(200)))
                .andExpect(jsonPath("$.enrolled", is(true)))
                .andExpect(jsonPath("$.status", is("ACTIVE")));
    }

    @Test
    void testCheckEnrollmentWhenNotEnrolled() throws Exception {
        mockMvc.perform(get("/api/access/check/999/888"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId", is(999)))
                .andExpect(jsonPath("$.courseId", is(888)))
                .andExpect(jsonPath("$.enrolled", is(false)))
                .andExpect(jsonPath("$.status", is("NOT_ENROLLED")));
    }

    @Test
    void testValidateEndpoint() throws Exception {
        EnrollRequest req = new EnrollRequest(3L, 300L);
        mockMvc.perform(post("/api/access/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/access/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrolled", is(true)));
    }

    @Test
    void testGetUserEnrollments() throws Exception {
        mockMvc.perform(post("/api/access/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EnrollRequest(5L, 101L))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/access/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EnrollRequest(5L, 102L))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/access/user/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void testUnenrollAndGetCourseEnrollments() throws Exception {
        mockMvc.perform(post("/api/access/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EnrollRequest(8L, 800L))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/access/course/800"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(delete("/api/access/unenroll/8/800"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/access/check/8/800"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrolled", is(false)));
    }
}
