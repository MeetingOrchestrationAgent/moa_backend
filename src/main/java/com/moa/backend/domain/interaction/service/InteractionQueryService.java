package com.moa.backend.domain.interaction.service;

import com.moa.backend.domain.interaction.dto.InteractionResponse;
import com.moa.backend.domain.interaction.entity.Interaction;
import com.moa.backend.domain.interaction.entity.InteractionEvidence;
import com.moa.backend.domain.interaction.enums.InteractionChannel;
import com.moa.backend.domain.interaction.repository.InteractionEvidenceRepository;
import com.moa.backend.domain.interaction.repository.InteractionRepository;
import com.moa.backend.domain.meeting.service.ParticipantService;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InteractionQueryService {

    private final ParticipantService participantService;
    private final InteractionRepository interactions;
    private final InteractionEvidenceRepository evidence;

    public record History(List<InteractionResponse> items, Long nextCursor) {
    }

    public record Detail(InteractionResponse interaction, List<InteractionEvidence> evidence) {
    }

    public History history(UUID meetingId, Long userId, Long cursor, int size, InteractionChannel channel) {
        participantService.requireParticipant(meetingId, userId);

        if (size < 1 || size > 100 || (cursor != null && cursor < 1) || channel != InteractionChannel.CHAT) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }

        List<Interaction> rows = interactions.findByMeetingIdAndChannelAndIdLessThanOrderByIdDesc(
                meetingId, channel, cursor == null ? Long.MAX_VALUE : cursor, PageRequest.of(0, size + 1));
        List<InteractionResponse> items = rows.stream().limit(size).map(InteractionResponse::from).toList();

        return new History(items, rows.size() > size ? items.getLast().getInteractionId() : null);
    }

    public Detail detail(UUID meetingId, Long userId, Long interactionId) {
        participantService.requireParticipant(meetingId, userId);

        Interaction interaction = interactions.findByMeetingIdAndChannelAndId(meetingId, InteractionChannel.CHAT, interactionId)
                .orElseThrow(() -> new CustomException(ErrorCode.INTERACTION_NOT_FOUND));

        return new Detail(InteractionResponse.from(interaction), evidence.findByInteractionIdOrderById(interactionId));
    }
}
