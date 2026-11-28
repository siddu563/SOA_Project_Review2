package com.learnknow.assignment.client;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Service
public class AiEvaluationClient {

    private final RestTemplate restTemplate;

    public AiEvaluationClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public record AiEvalResult(int score, boolean passed, String status, String feedback) {}

    public AiEvalResult evaluate(Long userId, String assignmentTitle, String code) {
        try {
            Map<String, Object> payload = Map.of(
                    "userId", userId,
                    "assignmentTitle", assignmentTitle != null ? assignmentTitle : "Assignment",
                    "code", code
            );
            AiEvalResult result = restTemplate.postForObject(
                    "http://AI-SERVICE/api/ai/evaluate",
                    payload,
                    AiEvalResult.class
            );
            if (result != null) {
                return result;
            }
        } catch (RestClientException ignored) {
            // Graceful degradation when AI-SERVICE is temporarily unreachable
        }
        return new AiEvalResult(0, false, "SUBMITTED", "Submission recorded (AI auto-evaluation unavailable)");
    }
}
