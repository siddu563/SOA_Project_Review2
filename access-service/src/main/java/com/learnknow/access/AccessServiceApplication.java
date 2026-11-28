package com.learnknow.access;

import com.learnknow.access.client.CourseVerificationClient;
import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;

@SpringBootApplication
public class AccessServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AccessServiceApplication.class, args);
    }

    @Bean
    @LoadBalanced
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }

    @Entity
    @Table(
            name = "enrollments",
            uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "course_id"})
    )
    public static class Enrollment {
        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        public Long id;

        @Column(name = "user_id", nullable = false)
        public Long userId;

        @Column(name = "course_id", nullable = false)
        public Long courseId;

        @Column(nullable = false)
        public String status = "ACTIVE";

        public Instant enrolledAt = Instant.now();
    }

    public record EnrollRequest(
            @NotNull(message = "userId must not be null") Long userId,
            @NotNull(message = "courseId must not be null") Long courseId
    ) {}

    public record AccessCheckResponse(
            Long userId,
            Long courseId,
            boolean enrolled,
            String status
    ) {}

    @RestController
    @RequestMapping("/api/access")
    public static class AccessController {
        private final EnrollmentRepository repository;
        private final CourseVerificationClient courseClient;

        public AccessController(EnrollmentRepository repository, CourseVerificationClient courseClient) {
            this.repository = repository;
            this.courseClient = courseClient;
        }

        @PostMapping("/enroll")
        @ResponseStatus(HttpStatus.CREATED)
        @Transactional
        public Enrollment enroll(@Valid @RequestBody EnrollRequest request) {
            courseClient.verifyCourseExists(request.courseId());
            Enrollment enrollment = repository.findByUserIdAndCourseId(request.userId(), request.courseId())
                    .orElseGet(Enrollment::new);
            enrollment.userId = request.userId();
            enrollment.courseId = request.courseId();
            enrollment.status = "ACTIVE";
            enrollment.enrolledAt = Instant.now();
            return repository.save(enrollment);
        }

        @GetMapping("/user/{userId}")
        @Transactional(readOnly = true)
        public List<Enrollment> getByUser(@PathVariable("userId") Long userId) {
            return repository.findByUserId(userId);
        }

        @GetMapping("/course/{courseId}")
        @Transactional(readOnly = true)
        public List<Enrollment> getByCourse(@PathVariable("courseId") Long courseId) {
            return repository.findByCourseId(courseId);
        }

        @GetMapping("/check/{userId}/{courseId}")
        @Transactional(readOnly = true)
        public AccessCheckResponse check(
                @PathVariable("userId") Long userId,
                @PathVariable("courseId") Long courseId) {
            return repository.findByUserIdAndCourseId(userId, courseId)
                    .map(e -> new AccessCheckResponse(userId, courseId, "ACTIVE".equalsIgnoreCase(e.status), e.status))
                    .orElseGet(() -> new AccessCheckResponse(userId, courseId, false, "NOT_ENROLLED"));
        }

        @PostMapping("/validate")
        @Transactional(readOnly = true)
        public AccessCheckResponse validate(@Valid @RequestBody EnrollRequest request) {
            return check(request.userId(), request.courseId());
        }

        @DeleteMapping("/unenroll/{userId}/{courseId}")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Transactional
        public void unenroll(
                @PathVariable("userId") Long userId,
                @PathVariable("courseId") Long courseId) {
            Enrollment enrollment = repository.findByUserIdAndCourseId(userId, courseId)
                    .orElseThrow(() -> new NoSuchElementException(
                            "Enrollment not found for userId: " + userId + " and courseId: " + courseId));
            repository.delete(enrollment);
        }
    }
}
