package com.learnknow.certificate;

import com.learnknow.certificate.client.PlatformIntegrationClient;
import com.learnknow.certificate.model.Certificate;
import com.learnknow.certificate.repository.CertificateRepository;
import jakarta.servlet.http.HttpServletRequest;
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
import java.util.UUID;

@SpringBootApplication
public class CertificateServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CertificateServiceApplication.class, args);
    }

    @Bean
    @LoadBalanced
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }

    public record IssueCertificateRequest(
            @NotNull(message = "userId must not be null") Long userId,
            @NotNull(message = "courseId must not be null") Long courseId
    ) {}

    public record VerifyCertificateResponse(
            boolean valid,
            String certificateCode,
            Long userId,
            String studentName,
            Long courseId,
            String courseTitle,
            double completionPercent,
            Instant issuedAt
    ) {}

    public record CertificateStatsResponse(Long userId, int totalCertificates) {}

    @RestController
    @RequestMapping("/api/certificates")
    public static class CertificateController {
        private final CertificateRepository repository;
        private final PlatformIntegrationClient integrationClient;

        public CertificateController(CertificateRepository repository, PlatformIntegrationClient integrationClient) {
            this.repository = repository;
            this.integrationClient = integrationClient;
        }

        @PostMapping("/issue")
        @ResponseStatus(HttpStatus.CREATED)
        @Transactional
        public Certificate issue(
                @Valid @RequestBody IssueCertificateRequest req,
                HttpServletRequest httpRequest) {
            return repository.findByUserIdAndCourseId(req.userId(), req.courseId())
                    .orElseGet(() -> {
                        PlatformIntegrationClient.VerifiedCompletion verified = integrationClient.verifyEligibility(
                                req.userId(),
                                req.courseId(),
                                httpRequest.getHeader("Authorization"),
                                httpRequest.getHeader("X-User-Email"),
                                httpRequest.getHeader("X-User-Role")
                        );
                        Certificate cert = new Certificate();
                        cert.certificateCode = "LK-CERT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                        cert.userId = req.userId();
                        cert.studentName = verified.studentName();
                        cert.courseId = req.courseId();
                        cert.courseTitle = verified.courseTitle();
                        cert.completionPercent = verified.completionPercent();
                        cert.issuedAt = Instant.now();
                        return repository.save(cert);
                    });
        }

        @GetMapping("/user/{userId}")
        @Transactional(readOnly = true)
        public List<Certificate> getByUser(@PathVariable("userId") Long userId) {
            return repository.findByUserIdOrderByIssuedAtDesc(userId);
        }

        @GetMapping("/stats/{userId}")
        @Transactional(readOnly = true)
        public CertificateStatsResponse getUserStats(@PathVariable("userId") Long userId) {
            int count = repository.findByUserIdOrderByIssuedAtDesc(userId).size();
            return new CertificateStatsResponse(userId, count);
        }

        @GetMapping("/verify/{certificateCode}")
        @Transactional(readOnly = true)
        public VerifyCertificateResponse verify(@PathVariable("certificateCode") String certificateCode) {
            Certificate cert = repository.findByCertificateCodeIgnoreCase(certificateCode.trim())
                    .orElseThrow(() -> new NoSuchElementException("Certificate not found with code: " + certificateCode));
            return new VerifyCertificateResponse(
                    true,
                    cert.certificateCode,
                    cert.userId,
                    cert.studentName,
                    cert.courseId,
                    cert.courseTitle,
                    cert.completionPercent,
                    cert.issuedAt
            );
        }

        @DeleteMapping("/{id}")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Transactional
        public void delete(@PathVariable("id") Long id) {
            Certificate cert = repository.findById(id)
                    .orElseThrow(() -> new NoSuchElementException("Certificate not found with id: " + id));
            repository.delete(cert);
        }
    }
}
