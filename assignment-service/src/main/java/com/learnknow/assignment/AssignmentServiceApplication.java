package com.learnknow.assignment;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.learnknow.assignment.client.AccessVerificationClient;
import com.learnknow.assignment.client.AiEvaluationClient;
import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

@SpringBootApplication
public class AssignmentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AssignmentServiceApplication.class, args);
    }

    @Bean
    @LoadBalanced
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }

    @Entity
    @Table(name = "assignments")
    public static class Assignment {
        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        public Long id;

        @Column(nullable = false)
        public Long courseId;

        @Column(nullable = false)
        public String title;

        public String description;

        public LocalDateTime dueDate;

        @OneToMany(mappedBy = "assignment", cascade = CascadeType.ALL, orphanRemoval = true)
        @JsonIgnore
        public List<Submission> submissions = new ArrayList<>();
    }

    @Entity
    @Table(name = "submissions")
    public static class Submission {
        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        public Long id;

        @ManyToOne(fetch = FetchType.LAZY)
        @JoinColumn(name = "assignment_id", nullable = false)
        @JsonIgnore
        public Assignment assignment;

        @Column(name = "assignment_id", insertable = false, updatable = false)
        public Long assignmentId;

        @Column(nullable = false)
        public Long userId;

        @Column(columnDefinition = "TEXT", nullable = false)
        public String code;

        public String status = "SUBMITTED";

        public Integer score;

        @Column(columnDefinition = "TEXT")
        public String feedback;

        public Instant submittedAt = Instant.now();
    }

    public record AssignmentRequest(
            @NotNull(message = "courseId must not be null") Long courseId,
            @NotBlank(message = "title must not be blank") String title,
            String description,
            LocalDateTime dueDate
    ) {}

    public record SubmitRequest(
            @NotNull(message = "userId must not be null") Long userId,
            @NotBlank(message = "code must not be blank") String code
    ) {}

    @RestController
    @RequestMapping("/api/assignments")
    public static class AssignmentController {
        private final AssignmentRepository assignmentRepository;
        private final SubmissionRepository submissionRepository;
        private final AccessVerificationClient accessClient;
        private final AiEvaluationClient aiEvaluationClient;

        public AssignmentController(
                AssignmentRepository assignmentRepository,
                SubmissionRepository submissionRepository,
                AccessVerificationClient accessClient,
                AiEvaluationClient aiEvaluationClient) {
            this.assignmentRepository = assignmentRepository;
            this.submissionRepository = submissionRepository;
            this.accessClient = accessClient;
            this.aiEvaluationClient = aiEvaluationClient;
        }

        @GetMapping
        @Transactional(readOnly = true)
        public List<Assignment> getAll() {
            return assignmentRepository.findAll();
        }

        @GetMapping("/course/{courseId}")
        @Transactional(readOnly = true)
        public List<Assignment> getByCourse(@PathVariable("courseId") Long courseId) {
            return assignmentRepository.findByCourseId(courseId);
        }

        @GetMapping("/{id}")
        @Transactional(readOnly = true)
        public Assignment getById(@PathVariable("id") Long id) {
            return assignmentRepository.findById(id)
                    .orElseThrow(() -> new NoSuchElementException("Assignment not found with id: " + id));
        }

        @PostMapping
        @ResponseStatus(HttpStatus.CREATED)
        @Transactional
        public Assignment create(@Valid @RequestBody AssignmentRequest r) {
            Assignment a = new Assignment();
            a.courseId = r.courseId();
            a.title = r.title().trim();
            a.description = r.description();
            a.dueDate = r.dueDate() != null ? r.dueDate() : LocalDateTime.now().plusWeeks(1);
            return assignmentRepository.save(a);
        }

        @PutMapping("/{id}")
        @Transactional
        public Assignment update(@PathVariable("id") Long id, @Valid @RequestBody AssignmentRequest r) {
            Assignment a = getById(id);
            a.courseId = r.courseId();
            a.title = r.title().trim();
            a.description = r.description();
            if (r.dueDate() != null) {
                a.dueDate = r.dueDate();
            }
            return assignmentRepository.save(a);
        }

        @DeleteMapping("/{id}")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Transactional
        public void delete(@PathVariable("id") Long id) {
            Assignment a = getById(id);
            assignmentRepository.delete(a);
        }

        @PostMapping("/{assignmentId}/submit")
        @Transactional
        public Submission submit(
                @PathVariable("assignmentId") Long assignmentId,
                @Valid @RequestBody SubmitRequest r) {
            Assignment assignment = getById(assignmentId);
            accessClient.verifyEnrolled(r.userId(), assignment.courseId);

            AiEvaluationClient.AiEvalResult eval = aiEvaluationClient.evaluate(
                    r.userId(), assignment.title, r.code().trim());

            Submission s = submissionRepository.findByAssignmentIdAndUserId(assignmentId, r.userId())
                    .orElseGet(Submission::new);
            s.assignment = assignment;
            s.assignmentId = assignmentId;
            s.userId = r.userId();
            s.code = r.code().trim();
            s.status = eval != null && eval.status() != null ? eval.status() : "SUBMITTED";
            s.score = eval != null ? eval.score() : null;
            s.feedback = eval != null ? eval.feedback() : null;
            s.submittedAt = Instant.now();
            return submissionRepository.save(s);
        }

        @GetMapping("/{assignmentId}/submissions/{userId}")
        @Transactional(readOnly = true)
        public Submission getSubmission(
                @PathVariable("assignmentId") Long assignmentId,
                @PathVariable("userId") Long userId) {
            return submissionRepository.findByAssignmentIdAndUserId(assignmentId, userId)
                    .orElseThrow(() -> new NoSuchElementException(
                            "Submission not found for assignmentId: " + assignmentId + " and userId: " + userId));
        }
    }
}
