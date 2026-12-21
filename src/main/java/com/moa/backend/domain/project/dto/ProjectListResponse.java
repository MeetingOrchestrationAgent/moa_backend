package com.moa.backend.domain.project.dto;

import java.util.List;

public record ProjectListResponse(List<ProjectResponse> items, String nextCursor) {
}
