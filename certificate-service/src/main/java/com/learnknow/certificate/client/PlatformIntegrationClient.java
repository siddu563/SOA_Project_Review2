package com.learnknow.certificate.client;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;
import java.util.NoSuchElementException;

@Service
public class PlatformIntegrationClient {

    private final RestTemplate restTemplate;

    public PlatformIntegrationClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public record VerifiedCompletion(String studentName, String courseTitle, double completionPercent) {}

    @SuppressWarnings("unchecked")
    public VerifiedCompletion verifyEligibility(Long userId, Long courseId, String authHeader, String userEmail, String userRole) {
        HttpHeaders headers = new HttpHeaders();
        if (authHeader != null && !authHeader.isBlank()) {
            headers.set("Authorization", authHeader);
        }
        if (userEmail != null && !userEmail.isBlank()) {
            headers.set("X-User-Email", userEmail);
        }
        if (userRole != null && !userRole.isBlank()) {
            headers.set("X-User-Role", userRole);
        }
        HttpEntity<Void> entity = new HttpEntity<>(headers);

        // 1. Verify student exists via AUTH-SERVICE
        String studentName;
        try {
            ResponseEntity<Map> userResp = restTemplate.exchange(
                    "http://AUTH-SERVICE/api/auth/users/" + userId,
                    HttpMethod.GET,
                    entity,
                    Map.class
            );
            Map<String, Object> userBody = userResp.getBody();
            studentName = userBody != null && userBody.get("name") != null
                    ? String.valueOf(userBody.get("name"))
                    : "Student #" + userId;
        } catch (HttpClientErrorException.NotFound ex) {
            throw new NoSuchElementException("User not found with id: " + userId);
        } catch (RestClientException ex) {
            throw new IllegalStateException("Auth Service unavailable while verifying userId: " + userId, ex);
        }

        // 2. Verify course exists via COURSE-SERVICE
        String courseTitle;
        try {
            Map<String, Object> courseBody = restTemplate.getForObject(
                    "http://COURSE-SERVICE/api/courses/" + courseId,
                    Map.class
            );
            courseTitle = courseBody != null && courseBody.get("title") != null
                    ? String.valueOf(courseBody.get("title"))
                    : "Course #" + courseId;
        } catch (HttpClientErrorException.NotFound ex) {
            throw new NoSuchElementException("Course not found with id: " + courseId);
        } catch (RestClientException ex) {
            throw new IllegalStateException("Course Service unavailable while verifying courseId: " + courseId, ex);
        }

        // 3. Verify enrollment via ACCESS-SERVICE
        try {
            Map<String, Object> accessBody = restTemplate.getForObject(
                    "http://ACCESS-SERVICE/api/access/check/" + userId + "/" + courseId,
                    Map.class
            );
            boolean enrolled = accessBody != null && Boolean.TRUE.equals(accessBody.get("enrolled"));
            if (!enrolled) {
                throw new IllegalArgumentException("User " + userId + " is not enrolled in course " + courseId);
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (RestClientException ex) {
            throw new IllegalStateException("Access Service unavailable while checking enrollment", ex);
        }

        // 4. Verify 100% completion via USAGE-SERVICE
        double completionPercent;
        try {
            Map<String, Object> progressBody = restTemplate.getForObject(
                    "http://USAGE-SERVICE/api/usage/progress/" + userId + "/" + courseId,
                    Map.class
            );
            Object pctObj = progressBody != null ? progressBody.get("completionPercent") : null;
            completionPercent = pctObj instanceof Number n ? n.doubleValue() : 0.0;
            if (completionPercent < 100.0) {
                throw new IllegalArgumentException(
                        "Course completion must be 100% to issue certificate (current: " + completionPercent + "%)");
            }
        } catch (HttpClientErrorException.NotFound ex) {
            throw new IllegalArgumentException(
                    "No progress recorded for user " + userId + " in course " + courseId + ". Complete 100% first.");
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (RestClientException ex) {
            throw new IllegalStateException("Usage Service unavailable while checking course progress", ex);
        }

        return new VerifiedCompletion(studentName, courseTitle, completionPercent);
    }
}
