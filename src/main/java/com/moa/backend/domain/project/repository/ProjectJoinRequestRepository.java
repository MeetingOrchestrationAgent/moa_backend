package com.moa.backend.domain.project.repository;

import com.moa.backend.domain.project.dto.ProjectJoinRequestResponse;
import com.moa.backend.domain.project.entity.ProjectJoinRequest;
import com.moa.backend.domain.project.enums.ProjectJoinRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProjectJoinRequestRepository extends JpaRepository<ProjectJoinRequest, Long> {

    Optional<ProjectJoinRequest> findByIdAndProjectId(Long id, Long projectId);

    Optional<ProjectJoinRequest> findFirstByProjectIdAndUserIdOrderByIdDesc(Long projectId, Long userId);

    @Query("""
            select new com.moa.backend.domain.project.dto.ProjectJoinRequestResponse(request, account.name, account.email)
            from ProjectJoinRequest request join User account on account.id = request.userId
            where request.projectId = :projectId and request.status = :status
            order by request.id desc
            """)
    List<ProjectJoinRequestResponse> findRequests(Long projectId, ProjectJoinRequestStatus status);
}
