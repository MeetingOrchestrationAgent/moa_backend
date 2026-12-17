package com.moa.backend.domain.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class WebexUserInfo {

    private String issuer;

    private String subject;

    private String webexUserId;

    private String email;

    private String name;

    private String returnTo;
}
