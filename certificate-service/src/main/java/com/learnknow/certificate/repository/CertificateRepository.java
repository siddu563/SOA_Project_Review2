package com.learnknow.certificate.repository;

import com.learnknow.certificate.model.Certificate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CertificateRepository extends JpaRepository<Certificate, Long> {
    Optional<Certificate> findByUserIdAndCourseId(Long userId, Long courseId);
    Optional<Certificate> findByCertificateCodeIgnoreCase(String certificateCode);
    List<Certificate> findByUserIdOrderByIssuedAtDesc(Long userId);
}
