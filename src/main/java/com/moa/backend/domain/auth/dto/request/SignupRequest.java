package com.moa.backend.domain.auth.dto.request;

import com.moa.backend.domain.user.dto.AgreementRequest;
import lombok.Getter;

@Getter
public class SignupRequest extends AgreementRequest {

    private String ticket;
}
