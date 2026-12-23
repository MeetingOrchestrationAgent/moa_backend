package com.moa.backend.domain.interaction.repository;

import com.moa.backend.domain.interaction.entity.InteractionEvidence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Collection;

public interface InteractionEvidenceRepository extends JpaRepository<InteractionEvidence, Long> {

    List<InteractionEvidence> findByInteractionIdOrderById(Long interactionId);

    List<InteractionEvidence> findByInteractionIdInOrderById(Collection<Long> interactionIds);
}
