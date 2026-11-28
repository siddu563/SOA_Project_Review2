package com.learnknow.assignment.client;

import com.learnknow.assignment.exception.EnrollmentRequiredException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

@Service
public class AccessVerificationClient {

    private final RestTemplate restTemplate;

    public AccessVerificationClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public record AccessCheckDto(Long userId, Long courseId, boolean enrolled, String status) {}

    public void verifyEnrolled(Long userId, Long courseId) {
        try {
            AccessCheckDto result = restTemplate.getForObject(
                    "http://ACCESS-SERVICE/api/access/check/" + userId + "/" + courseId,
                    AccessCheckDto.class);
            if (result == null || !result.enrolled()) {
                throw new EnrollmentRequiredException(
                        "User " + userId + " must be enrolled in course " + courseId + " before submitting");
            }
        } catch (EnrollmentRequiredException ex) {
            throw ex;
        } catch (RestClientException ex) {
            throw new IllegalStateException(
                    "Access Service unavailable while verifying enrollment for userId: " + userId, ex);
        }
    }
}
