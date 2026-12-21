package com.moa.backend.domain.project.repository;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ProjectDeletionRepository {

    private static final String PROJECT_MEETINGS = "(select meetingId from Meeting where projectId = :projectId)";

    private final EntityManager entityManager;

    public void deleteRelatedRecords(Long projectId) {
        // 회의와 문답을 삭제하기 전에 해당 ID로 연결된 하위 기록부터 지운다.
        deleteRecords("delete from InteractionEvidence where interactionId in "
                + "(select id from Interaction where meetingId in " + PROJECT_MEETINGS + ")", projectId);
        deleteRecords("delete from Interaction where meetingId in " + PROJECT_MEETINGS, projectId);
        deleteRecords("delete from MeetingSummary where meetingId in " + PROJECT_MEETINGS, projectId);
        deleteRecords("delete from TranscriptSegment where meetingId in " + PROJECT_MEETINGS, projectId);
        deleteRecords("delete from Participant where projectId = :projectId", projectId);
        deleteRecords("delete from Meeting where projectId = :projectId", projectId);
        deleteRecords("delete from ProjectMember where id.projectId = :projectId", projectId);
    }

    private void deleteRecords(String query, Long projectId) {
        entityManager.createQuery(query).setParameter("projectId", projectId).executeUpdate();
    }
}
