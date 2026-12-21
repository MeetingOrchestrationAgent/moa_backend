package com.moa.backend.domain.interaction.controller;

import com.moa.backend.domain.interaction.dto.InteractionResponse;
import com.moa.backend.domain.interaction.dto.QuestionRequest;
import com.moa.backend.domain.interaction.enums.InteractionChannel;
import com.moa.backend.domain.interaction.service.InteractionQueryService;
import com.moa.backend.domain.interaction.service.InteractionService;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/meetings/{meetingId}/interactions")
public class InteractionController implements InteractionApi {

    private final InteractionQueryService queries;
    private final InteractionService interactions;

    @PostMapping
    @Override
    public ResponseEntity<InteractionResponse> askQuestion(@PathVariable UUID meetingId,
                                                           @AuthenticationPrincipal Long userId,
                                                           @RequestBody QuestionRequest request) {
        if (request.channel() != null && request.channel() != InteractionChannel.CHAT) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
        return ResponseEntity.accepted().body(interactions.ask(meetingId, userId, request.questionText()));
    }

    @PostMapping("/{interactionId}/cancel")
    @Override
    public InteractionResponse cancelInteraction(@PathVariable UUID meetingId, @PathVariable Long interactionId,
                                                 @AuthenticationPrincipal Long userId) {
        return interactions.cancel(meetingId, userId, interactionId);
    }

    @GetMapping
    @Override
    public InteractionQueryService.History listInteractions(@PathVariable UUID meetingId, @AuthenticationPrincipal Long userId,
                                                            @RequestParam(required = false) Long cursor, @RequestParam(defaultValue = "20") int size,
                                                            @RequestParam(defaultValue = "CHAT") InteractionChannel channel) {
        return queries.history(meetingId, userId, cursor, size, channel);
    }

    @GetMapping("/{interactionId}")
    @Override
    public InteractionQueryService.Detail getInteraction(@PathVariable UUID meetingId, @PathVariable Long interactionId,
                                                         @AuthenticationPrincipal Long userId) {
        return queries.detail(meetingId, userId, interactionId);
    }

}
