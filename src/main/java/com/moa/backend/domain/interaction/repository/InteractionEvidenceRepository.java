package com.moa.backend.domain.interaction.repository;

import com.moa.backend.domain.interaction.entity.InteractionEvidence;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InteractionEvidenceRepository extends JpaRepository<InteractionEvidence, Long> {

    List<InteractionEvidence> findByInteractionIdOrderById(Long interactionId);
}
