package com.moa.backend.domain.project.repository;

import com.moa.backend.domain.project.dto.ProjectResponse;
import com.moa.backend.domain.project.entity.Project;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Project> findLockedById(Long id);

    @Query("""
            select new com.moa.backend.domain.project.dto.ProjectResponse(project, membership.role)
            from Project project join ProjectMember membership on membership.id.projectId = project.id
            where membership.id.userId = :userId and membership.removedAt is null
              and (:cursor is null or project.id < :cursor)
            order by project.id desc
            """)
    List<ProjectResponse> findMyProjects(Long userId, Long cursor, Pageable pageable);
}
