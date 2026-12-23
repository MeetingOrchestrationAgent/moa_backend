package com.moa.backend.domain.meeting.dto;

import com.moa.backend.domain.meeting.enums.VoiceCollectionStatus;

public record CollectionResponse(VoiceCollectionStatus collectionStatus, boolean consentSatisfied) {
}
