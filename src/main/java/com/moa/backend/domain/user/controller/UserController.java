package com.moa.backend.domain.user.controller;

import com.moa.backend.domain.user.dto.UserResponse;
import com.moa.backend.domain.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController implements UserApi {

    private final UserService users;

    @GetMapping("/me")
    @Override
    public UserResponse getUser(@AuthenticationPrincipal Long userId) {
        return users.getUser(userId);
    }
}
