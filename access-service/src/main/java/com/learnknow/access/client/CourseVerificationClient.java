package com.learnknow.access.client;

import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;
import java.util.NoSuchElementException;

@Service
public class CourseVerificationClient {

    private final RestTemplate restTemplate;

    public CourseVerificationClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public void verifyCourseExists(Long courseId) {
        try {
            restTemplate.getForObject("http://COURSE-SERVICE/api/courses/" + courseId, Map.class);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new NoSuchElementException("Course not found with id: " + courseId);
        } catch (RestClientException ex) {
            throw new IllegalStateException("Course Service unavailable while verifying courseId: " + courseId, ex);
        }
    }
}
