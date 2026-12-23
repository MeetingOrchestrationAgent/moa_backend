package com.moa.backend.domain.interaction.repository;

import com.moa.backend.domain.interaction.entity.Interaction;
import com.moa.backend.domain.interaction.enums.InteractionChannel;
import com.moa.backend.domain.interaction.enums.InteractionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InteractionRepository extends JpaRepository<Interaction, Long> {

    List<Interaction> findByMeetingIdAndChannelOrderByIdAsc(UUID meetingId, InteractionChannel channel);

    List<Interaction> findByMeetingIdAndChannelAndIdLessThanOrderByIdDesc(UUID meetingId, InteractionChannel channel, Long cursor, Pageable pageable);

    Optional<Interaction> findByMeetingIdAndChannelAndId(UUID meetingId, InteractionChannel channel, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Interaction> findFirstByMeetingIdAndStatusOrderByIdDesc(UUID meetingId, InteractionStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Interaction> findLockedById(Long id);
}
