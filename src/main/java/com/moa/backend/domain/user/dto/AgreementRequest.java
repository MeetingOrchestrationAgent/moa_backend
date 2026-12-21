package com.moa.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;

@Getter
public class AgreementRequest {

    @Schema(
            description = """
                    서비스 이용약관 동의

                    - 가입하려면 `true`여야 합니다.
                    """
    )
    private Boolean serviceTerms;

    @Schema(
            description = """
                    개인정보 처리 동의

                    - 가입하려면 `true`여야 합니다.
                    """
    )
    private Boolean privacy;

    @Schema(
            description = """
                    회의 음성 수집 및 전사 동의

                    - 가입하려면 `true`여야 합니다.
                    """
    )
    private Boolean voiceCollection;

    @Schema(
            description = """
                    마케팅 수신 동의 여부입니다

                    - 수신에 동의하지 않으면 `false`를 전달합니다.
                    """
    )
    private Boolean marketing;
}
