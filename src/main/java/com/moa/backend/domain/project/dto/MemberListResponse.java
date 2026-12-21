package com.moa.backend.domain.project.dto;

import java.util.List;

public record MemberListResponse(List<MemberResponse> items, String nextCursor) {
}
