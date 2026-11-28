package com.learnknow.ai;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InteractionRepository extends JpaRepository<AiServiceApplication.AIInteraction, Long> {
    List<AiServiceApplication.AIInteraction> findByUserIdOrderByTimestampDesc(Long userId);
}
