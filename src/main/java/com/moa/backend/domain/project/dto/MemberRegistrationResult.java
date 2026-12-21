package com.moa.backend.domain.project.dto;

import java.util.List;

public record MemberRegistrationResult(List<MemberResponse> members, boolean hasNewMembers) {
}
