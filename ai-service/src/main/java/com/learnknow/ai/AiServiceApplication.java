package com.learnknow.ai;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;

@SpringBootApplication
public class AiServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiServiceApplication.class, args);
    }

    @Entity
    @Table(name = "ai_interactions")
    public static class AIInteraction {
        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        public Long id;

        @Column(nullable = false)
        public Long userId;

        @Column(columnDefinition = "TEXT", nullable = false)
        public String question;

        @Column(columnDefinition = "TEXT", nullable = false)
        public String response;

        public Instant timestamp = Instant.now();
    }

    public record AskRequest(
            @NotNull(message = "userId must not be null") Long userId,
            @NotBlank(message = "question must not be blank") String question
    ) {}

    public record AskResponse(
            Long id,
            String question,
            String response,
            Instant timestamp
    ) {}

    public record EvaluateCodeRequest(
            @NotNull(message = "userId must not be null") Long userId,
            String assignmentTitle,
            @NotBlank(message = "code must not be blank") String code
    ) {}

    public record EvaluateCodeResponse(
            int score,
            boolean passed,
            String status,
            String feedback
    ) {}

    @RestController
    @RequestMapping("/api/ai")
    public static class AiController {
        private final InteractionRepository repository;

        public AiController(InteractionRepository repository) {
            this.repository = repository;
        }

        @PostMapping("/ask")
        @Transactional
        public AskResponse ask(@Valid @RequestBody AskRequest r) {
            String q = r.question() == null ? "" : r.question().trim().toLowerCase();
            String answer;

            if (q.contains("nullpointer")) {
                answer = "A NullPointerException occurs when Java code tries to use an object reference that is null. Check the object reference before calling methods or fields, use Optional<T> where appropriate, and inspect the stack trace to identify the null assignment.";
            } else if (q.contains("recursion")) {
                answer = "Recursion occurs when a method calls itself. Always ensure: 1) A clear base case to terminate execution, and 2) Each recursive step progresses closer to the base case to prevent StackOverflowError.";
            } else if (q.contains("rest") || q.contains("api")) {
                answer = "A REST API exposes modular resources over HTTP. Best practices: use plural nouns in URLs (/api/courses), standard HTTP methods (GET, POST, PUT, DELETE), proper status codes (200, 201, 400, 401, 403, 404), and JSON representations.";
            } else if (q.contains("exception") || q.contains("error")) {
                answer = "Exceptions in Java represent unexpected conditions. Use checked exceptions for recoverable business conditions and unchecked (RuntimeException) for programming errors. Always log or wrap exceptions preserving the root cause.";
            } else {
                answer = "To solve this programming problem, break it down into inputs, expected outputs, edge cases, and small verifiable steps. Test each component independently with unit tests.";
            }

            AIInteraction interaction = new AIInteraction();
            interaction.userId = r.userId();
            interaction.question = r.question().trim();
            interaction.response = answer;
            interaction.timestamp = Instant.now();

            AIInteraction saved = repository.save(interaction);
            return new AskResponse(saved.id, saved.question, saved.response, saved.timestamp);
        }

        @PostMapping("/evaluate")
        @Transactional
        public EvaluateCodeResponse evaluateCode(@Valid @RequestBody EvaluateCodeRequest r) {
            String code = r.code().trim();
            int score = 35;
            StringBuilder feedback = new StringBuilder();

            if (code.contains("class ") || code.contains("def ") || code.contains("function ")) {
                score += 20;
            } else {
                feedback.append("Consider encapsulating logic inside a class or function. ");
            }

            if (code.contains("main(") || code.contains("return ") || code.contains("public ")) {
                score += 15;
            } else {
                feedback.append("Include an entry point or explicit return statement. ");
            }

            if (code.contains("System.out") || code.contains("print") || code.contains("if") || code.contains("for") || code.contains("while")) {
                score += 15;
            } else {
                feedback.append("Add control flow or output verification. ");
            }

            long openBraces = code.chars().filter(ch -> ch == '{').count();
            long closeBraces = code.chars().filter(ch -> ch == '}').count();
            if (code.length() >= 30 && openBraces == closeBraces) {
                score += 15;
            } else if (openBraces != closeBraces) {
                feedback.append("Unbalanced curly braces detected. ");
            } else {
                feedback.append("Submission is brief; expand implementation with edge-case handling. ");
            }

            score = Math.min(100, Math.max(0, score));
            boolean passed = score >= 50;
            String status = passed ? "GRADED" : "NEEDS_REVISION";
            String summary = feedback.isEmpty()
                    ? "Well-structured solution with balanced syntax and clear execution logic."
                    : feedback.toString().trim();

            AIInteraction log = new AIInteraction();
            log.userId = r.userId();
            log.question = "AUTO_EVALUATE: " + (r.assignmentTitle() != null ? r.assignmentTitle() : "Assignment");
            log.response = "Score=" + score + "/100 (" + status + "): " + summary;
            log.timestamp = Instant.now();
            repository.save(log);

            return new EvaluateCodeResponse(score, passed, status, summary);
        }

        @GetMapping("/topics")
        public List<String> getSupportedTopics() {
            return List.of("NullPointerException", "Recursion", "REST API", "Exceptions", "Code Auto-Evaluation");
        }

        @GetMapping("/history/{userId}")
        @Transactional(readOnly = true)
        public List<AIInteraction> getHistory(@PathVariable("userId") Long userId) {
            return repository.findByUserIdOrderByTimestampDesc(userId);
        }

        @DeleteMapping("/history/{id}")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Transactional
        public void deleteInteraction(@PathVariable("id") Long id) {
            AIInteraction interaction = repository.findById(id)
                    .orElseThrow(() -> new NoSuchElementException("AI interaction not found with id: " + id));
            repository.delete(interaction);
        }
    }
}
