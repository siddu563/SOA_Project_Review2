package com.learnknow.certificate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learnknow.certificate.CertificateServiceApplication.IssueCertificateRequest;
import com.learnknow.certificate.client.PlatformIntegrationClient;
import com.learnknow.certificate.client.PlatformIntegrationClient.VerifiedCompletion;
import com.learnknow.certificate.repository.CertificateRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class CertificateServiceTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CertificateRepository repository;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private PlatformIntegrationClient integrationClient;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    void testIssueAndVerifyCertificateSuccess() throws Exception {
        when(integrationClient.verifyEligibility(eq(1L), eq(10L), any(), any(), any()))
                .thenReturn(new VerifiedCompletion("Alice Student", "Cloud Native Java", 100.0));

        MvcResult issueResult = mockMvc.perform(post("/api/certificates/issue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new IssueCertificateRequest(1L, 10L))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.certificateCode", startsWith("LK-CERT-")))
                .andExpect(jsonPath("$.studentName", is("Alice Student")))
                .andExpect(jsonPath("$.courseTitle", is("Cloud Native Java")))
                .andExpect(jsonPath("$.completionPercent", is(100.0)))
                .andReturn();

        JsonNode issued = objectMapper.readTree(issueResult.getResponse().getContentAsString());
        String code = issued.get("certificateCode").asText();
        Long id = issued.get("id").asLong();

        mockMvc.perform(get("/api/certificates/verify/" + code))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid", is(true)))
                .andExpect(jsonPath("$.certificateCode", is(code)))
                .andExpect(jsonPath("$.studentName", is("Alice Student")));

        mockMvc.perform(get("/api/certificates/user/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/api/certificates/stats/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId", is(1)))
                .andExpect(jsonPath("$.totalCertificates", is(1)));

        mockMvc.perform(delete("/api/certificates/" + id))
                .andExpect(status().isNoContent());

        assertThat(repository.findById(id)).isEmpty();
    }

    @Test
    void testIssueCertificateIncompleteCourseReturns400() throws Exception {
        when(integrationClient.verifyEligibility(eq(2L), eq(20L), any(), any(), any()))
                .thenThrow(new IllegalArgumentException("Course completion must be 100% to issue certificate (current: 75.0%)"));

        MvcResult res = mockMvc.perform(post("/api/certificates/issue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new IssueCertificateRequest(2L, 20L))))
                .andExpect(status().isBadRequest())
                .andReturn();

        JsonNode err = objectMapper.readTree(res.getResponse().getContentAsString());
        assertThat(err.get("status").asInt()).isEqualTo(400);
        assertThat(err.get("message").asText()).contains("100%");
    }

    @Test
    void testVerifyUnknownCertificateReturns404() throws Exception {
        mockMvc.perform(get("/api/certificates/verify/LK-CERT-NOPE"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    void testPlatformIntegrationClientHttpContract() {
        RestTemplate rawRestTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.createServer(rawRestTemplate);
        PlatformIntegrationClient client = new PlatformIntegrationClient(rawRestTemplate);

        server.expect(requestTo("http://AUTH-SERVICE/api/auth/users/1"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"id\":1,\"name\":\"Alice Student\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://COURSE-SERVICE/api/courses/10"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"id\":10,\"title\":\"Spring Cloud\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://ACCESS-SERVICE/api/access/check/1/10"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"enrolled\":true}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://USAGE-SERVICE/api/usage/progress/1/10"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"completionPercent\":100.0}", MediaType.APPLICATION_JSON));

        VerifiedCompletion result = client.verifyEligibility(1L, 10L, "Bearer tok", "a@b.com", "STUDENT");
        assertThat(result.studentName()).isEqualTo("Alice Student");
        assertThat(result.courseTitle()).isEqualTo("Spring Cloud");
        assertThat(result.completionPercent()).isEqualTo(100.0);
        server.verify();

        server.reset();
        server.expect(requestTo("http://AUTH-SERVICE/api/auth/users/1"))
                .andRespond(withSuccess("{\"id\":1,\"name\":\"Alice\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://COURSE-SERVICE/api/courses/10"))
                .andRespond(withSuccess("{\"id\":10,\"title\":\"Spring Cloud\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://ACCESS-SERVICE/api/access/check/1/10"))
                .andRespond(withSuccess("{\"enrolled\":true}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://USAGE-SERVICE/api/usage/progress/1/10"))
                .andRespond(withSuccess("{\"completionPercent\":60.0}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.verifyEligibility(1L, 10L, null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("100%");
        server.verify();
    }
}
