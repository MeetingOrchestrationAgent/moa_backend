package com.moa.backend.domain.interaction.controller;

import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/meetings/{meetingId}/interactions")
public class InteractionController {

    @PostMapping
    public void askQuestion(@PathVariable UUID meetingId, @RequestHeader("Idempotency-Key") String idempotencyKey) {
    }

    @PostMapping("/{interactionId}/cancel")
    public void cancelInteraction(@PathVariable UUID meetingId, @PathVariable Long interactionId) {
    }

    @GetMapping
    public void listInteractions(@PathVariable UUID meetingId, @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "20") int size, @RequestParam(required = false) String channel) {
    }

    @GetMapping("/{interactionId}")
    public void getInteraction(@PathVariable UUID meetingId, @PathVariable Long interactionId) {
    }

}
