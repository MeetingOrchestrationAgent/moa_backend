package com.moa.backend.domain.meeting.dto;

import com.moa.backend.domain.meeting.enums.ConsentStatus;
import com.moa.backend.domain.meeting.enums.VoiceCollectionStatus;

public record ConsentResponse(ConsentStatus myConsent, VoiceCollectionStatus collectionStatus, boolean consentSatisfied) {
}
