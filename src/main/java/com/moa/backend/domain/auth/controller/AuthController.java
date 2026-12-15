package com.moa.backend.domain.auth.controller;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    @GetMapping("/webex/start")
    public void startWebexLogin(@RequestParam(required = false) String inviteCode) {
    }

    @GetMapping("/webex/callback")
    public void handleWebexCallback(@RequestParam String code, @RequestParam String state) {
    }

    @PostMapping("/token")
    public void exchangeTicket() {
    }
}
