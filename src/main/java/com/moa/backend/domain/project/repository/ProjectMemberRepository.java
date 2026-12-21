package com.moa.backend.domain.project.repository;

import com.moa.backend.domain.project.dto.MemberResponse;
import com.moa.backend.domain.project.entity.ProjectMember;
import com.moa.backend.domain.project.entity.ProjectMemberId;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, ProjectMemberId> {

    Optional<ProjectMember> findByIdAndRemovedAtIsNull(ProjectMemberId id);

    @Query("""
            select new com.moa.backend.domain.project.dto.MemberResponse(membership, account.name)
            from ProjectMember membership join User account on account.id = membership.id.userId
            where membership.id.projectId = :projectId and membership.removedAt is null
              and (:cursor is null or membership.id.userId < :cursor)
            order by membership.id.userId desc
            """)
    List<MemberResponse> findMembers(Long projectId, Long cursor, Pageable pageable);
}
