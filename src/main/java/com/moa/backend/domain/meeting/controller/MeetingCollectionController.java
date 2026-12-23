package com.moa.backend.domain.meeting.controller;

import com.moa.backend.domain.meeting.dto.CollectionRequest;
import com.moa.backend.domain.meeting.dto.CollectionResponse;
import com.moa.backend.domain.meeting.dto.ConsentRequest;
import com.moa.backend.domain.meeting.dto.ConsentResponse;
import com.moa.backend.domain.meeting.service.MeetingCollectionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/meetings/{meetingId}")
public class MeetingCollectionController implements MeetingCollectionApi {

    private final MeetingCollectionService collectionService;

    @PostMapping("/consent")
    @Override
    public ConsentResponse decideConsent(@PathVariable UUID meetingId, @AuthenticationPrincipal Long userId,
                                         @RequestBody ConsentRequest request) {
        return collectionService.decideConsent(meetingId, userId, request.decision());
    }

    @PostMapping("/collection")
    @Override
    public CollectionResponse controlCollection(@PathVariable UUID meetingId, @AuthenticationPrincipal Long userId,
                                                @RequestBody CollectionRequest request) {
        return collectionService.control(meetingId, userId, request.action());
    }
}
