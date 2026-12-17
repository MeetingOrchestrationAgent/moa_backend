package com.moa.backend.domain.user.dto;

import lombok.Getter;

@Getter
public class AgreementRequest {

    private Boolean serviceTerms;

    private Boolean privacy;

    private Boolean voiceCollection;

    private Boolean marketing;
}
