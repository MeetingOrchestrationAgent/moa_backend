package com.moa.backend.domain.project;

import com.moa.backend.domain.project.enums.ProjectRole;
import com.moa.backend.domain.project.service.ProjectMemberService;
import com.moa.backend.domain.project.service.ProjectService;
import com.moa.backend.domain.user.entity.User;
import com.moa.backend.domain.user.repository.UserRepository;
import com.moa.backend.global.security.jwt.JwtProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Transactional
class ProjectMemberApiTest {

    private static final String MEETINGS = "/api/v1/projects/{projectId}/meetings";
    private static final String MEMBERS = "/api/v1/projects/{projectId}/members";
    private static final String MEMBER = MEMBERS + "/{userId}";

    private final MockMvc mvc;
    private final UserRepository users;
    private final JwtProvider tokens;
    private final ProjectService projects;
    private final ProjectMemberService members;
    private final ObjectMapper mapper;

    ProjectMemberApiTest(WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = context.getBean(UserRepository.class);
        tokens = context.getBean(JwtProvider.class);
        projects = context.getBean(ProjectService.class);
        members = context.getBean(ProjectMemberService.class);
        mapper = context.getBean(ObjectMapper.class);
    }

    @Test
    void projectMemberRegistersMeetingAndBecomesHost() throws Exception {
        Long ownerId = registerUser();
        Long registrarId = registerUser();
        Long outsiderId = registerUser();
        String projectId = projects.createProject(ownerId, "회의 등록").getProjectId();
        members.addMembers(Long.valueOf(projectId), ownerId, List.of(emailFor(registrarId)));
        String webexMeetingId = UUID.randomUUID().toString();
        String webexJoinUrl = "https://example.webex.com/meet/team";
        String body = mapper.writeValueAsString(Map.of(
                "webexMeetingId", webexMeetingId, "title", "회의", "webexJoinUrl", webexJoinUrl));

        mvc.perform(post(MEETINGS, projectId).header("Authorization", bearer(outsiderId))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        String response = mvc.perform(post(MEETINGS, projectId).header("Authorization", bearer(registrarId))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.webexMeetingId").value(webexMeetingId))
                .andExpect(jsonPath("$.webexJoinUrl").value(webexJoinUrl))
                .andExpect(jsonPath("$.agentStatus").value("DISCONNECTED"))
                .andReturn().getResponse().getContentAsString();
        String meetingId = mapper.readTree(response).path("meetingId").asString();
        mvc.perform(get("/api/v1/meetings/{meetingId}/participants", meetingId)
                        .header("Authorization", bearer(registrarId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].userId").value(registrarId.toString()))
                .andExpect(jsonPath("$.items[0].role").value("HOST"));
        mvc.perform(post(MEETINGS, projectId).header("Authorization", bearer(registrarId))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEETING_EXISTS"))
                .andExpect(jsonPath("$.meetingId").value(meetingId));
    }

    @Test
    void inviteExposesWebexUrlOnlyAfterProjectOwnerApproves() throws Exception {
        Long ownerId = registerUser();
        Long guestId = registerUser();
        String projectId = projects.createProject(ownerId, "초대 테스트").getProjectId();
        String joinUrl = "https://example.webex.com/meet/team";
        String body = mapper.writeValueAsString(Map.of(
                "webexMeetingId", UUID.randomUUID().toString(), "title", "회의", "webexJoinUrl", joinUrl));
        String registered = mvc.perform(post(MEETINGS, projectId).header("Authorization", bearer(ownerId))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String meetingId = mapper.readTree(registered).path("meetingId").asString();
        String invite = mvc.perform(post("/api/v1/meetings/{meetingId}/invites", meetingId)
                        .header("Authorization", bearer(ownerId)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String inviteUrl = mapper.readTree(invite).path("inviteUrl").asString();
        String code = inviteUrl.substring(inviteUrl.lastIndexOf('/') + 1);

        String invitePath = "/api/v1/meeting-invites/{inviteCode}";
        mvc.perform(get(invitePath, code).header("Authorization", bearer(guestId)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.projectMember").value(false))
                .andExpect(jsonPath("$.webexJoinUrl").doesNotExist());
        String requestBody = mvc.perform(post(invitePath + "/join-requests", code).header("Authorization", bearer(guestId)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        String requestId = mapper.readTree(requestBody).path("requestId").asString();
        mvc.perform(post(invitePath + "/join-requests", code).header("Authorization", bearer(guestId)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.requestId").value(requestId));

        String requestsPath = "/api/v1/projects/{projectId}/join-requests";
        mvc.perform(get(requestsPath, projectId).header("Authorization", bearer(guestId)))
                .andExpect(status().isForbidden());
        mvc.perform(get(requestsPath, projectId).header("Authorization", bearer(ownerId)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].requestId").value(requestId));
        mvc.perform(patch(requestsPath + "/{requestId}", projectId, requestId)
                        .header("Authorization", bearer(ownerId)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));

        mvc.perform(get(invitePath, code).header("Authorization", bearer(guestId)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.webexJoinUrl").value(joinUrl));
        mvc.perform(post("/api/v1/meetings/{meetingId}/participants/me", meetingId)
                        .header("Authorization", bearer(guestId)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ATTENDEE"));
    }

    @Test
    void hostEndsMeetingAndRetriesReturnSameTimestamps() throws Exception {
        Long hostId = registerUser();
        String projectId = projects.createProject(hostId, "회의 종료").getProjectId();
        String body = mapper.writeValueAsString(Map.of("webexMeetingId", UUID.randomUUID().toString(), "title", "회의"));
        String registered = mvc.perform(post(MEETINGS, projectId).header("Authorization", bearer(hostId))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String meetingId = mapper.readTree(registered).path("meetingId").asString();

        String endPath = "/api/v1/meetings/{meetingId}/end";
        String ended = mvc.perform(post(endPath, meetingId).header("Authorization", bearer(hostId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meetingStatus").value("COMPLETED"))
                .andReturn().getResponse().getContentAsString();
        String endedAt = mapper.readTree(ended).path("endedAt").asString();
        Instant deleteAt = Instant.parse(mapper.readTree(ended).path("rawTranscriptDeleteAt").asString());
        assertEquals(Duration.ofDays(30), Duration.between(Instant.parse(endedAt), deleteAt));

        mvc.perform(post(endPath, meetingId).header("Authorization", bearer(hostId)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.endedAt").value(endedAt));
        mvc.perform(post("/api/v1/meetings/{meetingId}/interactions", meetingId)
                        .header("Authorization", bearer(hostId))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"questionText\":\"종료 후 질문\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEETING_ALREADY_ENDED"));
    }

    @Test
    void newAndReturningMembersHaveDifferentStatuses() throws Exception {
        Long ownerId = registerUser();
        Long memberId = registerUser();
        String projectId = projects.createProject(ownerId, "멤버 등록").getProjectId();
        String authorization = bearer(ownerId);
        Long secondMemberId = registerUser();
        String memberEmail = " " + emailFor(memberId).toUpperCase(Locale.ROOT) + " ";

        mvc.perform(post(MEMBERS, projectId).header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(emailRequest(memberEmail, emailFor(secondMemberId))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].userId").value(memberId.toString()))
                .andExpect(jsonPath("$[0].name").value("테스트"))
                .andExpect(jsonPath("$[1].userId").value(secondMemberId.toString()));
        mvc.perform(delete(MEMBER, projectId, memberId).header("Authorization", authorization))
                .andExpect(status().isNoContent());
        mvc.perform(post(MEMBERS, projectId).header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON).content(emailRequest(memberEmail)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].role").value("MEMBER"));
        mvc.perform(post(MEMBERS, projectId).header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON).content(emailRequest(memberEmail)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBER_ALREADY_EXISTS"));
    }

    @Test
    void cursorSkipsRemovedMembers() throws Exception {
        Long ownerId = registerUser();
        Long removedId = registerUser();
        Long memberId = registerUser();
        Long projectId = Long.valueOf(projects.createProject(ownerId, "조회").getProjectId());
        members.addMembers(projectId, ownerId, List.of(emailFor(removedId), emailFor(memberId)));
        members.removeMember(projectId, ownerId, removedId);

        String response = mvc.perform(get(MEMBERS, projectId).header("Authorization", bearer(memberId)).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].userId").value(memberId.toString()))
                .andExpect(jsonPath("$.items[0].name").value("테스트"))
                .andReturn().getResponse().getContentAsString();
        String cursor = mapper.readTree(response).path("nextCursor").asString();
        mvc.perform(get(MEMBERS, projectId).header("Authorization", bearer(memberId)).param("cursor", cursor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].userId").value(ownerId.toString()))
                .andExpect(jsonPath("$.nextCursor").isEmpty());
        mvc.perform(get(MEMBERS, projectId).header("Authorization", bearer(removedId)))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerCannotBeRemoved() throws Exception {
        Long ownerId = registerUser();
        String projectId = projects.createProject(ownerId, "소유자").getProjectId();
        mvc.perform(delete(MEMBER, projectId, ownerId).header("Authorization", bearer(ownerId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CANNOT_REMOVE_OWNER"));
    }

    @Test
    void rejectsInvalidUnknownAndAmbiguousEmail() throws Exception {
        Long ownerId = registerUser();
        String projectId = projects.createProject(ownerId, "이메일 초대").getProjectId();
        String authorization = bearer(ownerId);
        String duplicateEmail = UUID.randomUUID() + "@example.com";
        registerUser(duplicateEmail);
        registerUser(duplicateEmail);
        String validEmail = emailFor(registerUser());

        mvc.perform(post(MEMBERS, projectId).header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON).content(emailRequest(validEmail, "invalid")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mvc.perform(post(MEMBERS, projectId).header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON).content(emailRequest(UUID.randomUUID() + "@example.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
        mvc.perform(post(MEMBERS, projectId).header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON).content(emailRequest(duplicateEmail)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBER_EMAIL_AMBIGUOUS"));
        mvc.perform(post(MEMBERS, projectId).header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON).content(emailRequest(validEmail, validEmail)))
                .andExpect(status().isBadRequest());
        mvc.perform(get(MEMBERS, projectId).header("Authorization", authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    private String emailRequest(String... emails) {
        return mapper.writeValueAsString(Map.of("emails", emails));
    }

    private String emailFor(Long userId) {
        return users.findById(userId).orElseThrow().getEmail();
    }

    private Long registerUser() {
        return registerUser(UUID.randomUUID() + "@example.com");
    }

    private Long registerUser(String email) {
        String subject = UUID.randomUUID().toString();
        users.registerIfAbsent("test", subject, email, "테스트", subject);
        User user = users.findForSignup("test", subject).orElseThrow();
        user.agreeToTerms(false);
        return user.getId();
    }

    private String bearer(Long userId) {
        return "Bearer " + tokens.issueAccessToken(userId, Duration.ofMinutes(5));
    }
}
