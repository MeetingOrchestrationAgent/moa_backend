package com.moa.backend.domain.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class LoginTicket {

    private Long userId;

    private String returnTo;
}
