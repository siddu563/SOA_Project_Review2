package com.learnknow.certificate.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
        name = "certificates",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "course_id"})
)
public class Certificate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "certificate_code", nullable = false, unique = true)
    public String certificateCode;

    @Column(name = "user_id", nullable = false)
    public Long userId;

    @Column(nullable = false)
    public String studentName;

    @Column(name = "course_id", nullable = false)
    public Long courseId;

    @Column(nullable = false)
    public String courseTitle;

    @Column(nullable = false)
    public double completionPercent;

    public Instant issuedAt = Instant.now();
}
