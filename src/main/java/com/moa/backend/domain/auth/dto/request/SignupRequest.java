package com.moa.backend.domain.auth.dto.request;

import com.moa.backend.domain.user.dto.AgreementRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;

@Getter
public class SignupRequest extends AgreementRequest {

    @Schema(description = "Webex 인증 후 받은 일회용 티켓")
    private String ticket;
}
