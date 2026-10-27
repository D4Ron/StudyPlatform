package com.studyplatform.groups;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.security.JwtTokenProvider;
import com.studyplatform.groups.dto.chat.SendMessageRequest;
import com.studyplatform.groups.dto.group.CreateGroupRequest;
import com.studyplatform.groups.dto.group.GroupResponse;
import com.studyplatform.groups.dto.group.JoinGroupRequest;
import com.studyplatform.groups.service.ChatService;
import com.studyplatform.groups.service.GroupService;
import com.studyplatform.study.entity.Document;
import com.studyplatform.study.entity.Note;
import com.studyplatform.study.repository.DocumentRepository;
import com.studyplatform.study.repository.NoteRepository;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The three group endpoints the web client called and the server did not have.
 *
 * <p>The worst was the preview: the web join dialog keeps its button disabled until a
 * preview comes back, so with no endpoint behind it no web user could join a group by
 * code at all. Mobile joins directly, which is why nobody saw it.
 */
class GroupEndpointsTest extends AbstractIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtTokenProvider tokens;
    @Autowired private UserRepository users;
    @Autowired private GroupService groupService;
    @Autowired private ChatService chatService;
    @Autowired private NoteRepository notes;
    @Autowired private DocumentRepository documents;

    private User admin;
    private User student;
    private GroupResponse group;

    @BeforeEach
    void setUp() {
        admin = user("admin", true);
        student = user("student", true);
        CreateGroupRequest create = new CreateGroupRequest();
        create.setName("L3 Génie logiciel");
        create.setDescription("Révisions de fin de semestre");
        group = groupService.create(admin, create);
    }

    private User user(String prefix, boolean verified) {
        return users.save(User.builder()
                .email(prefix + "-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Ama").lastName(prefix)
                .accountType(AccountType.STUDENT).emailVerified(verified).build());
    }

    private String bearer(User u) {
        return "Bearer " + tokens.generateAccessToken(u.getId(), u.getEmail());
    }

    private void join(User u) {
        JoinGroupRequest request = new JoinGroupRequest();
        request.setInviteCode(group.getInviteCode());
        groupService.join(u, request);
    }

    // ── Preview ───────────────────────────────────────────────

    @Test
    @DisplayName("a valid code previews the group, so the web join button can enable")
    void previewByCode() throws Exception {
        mockMvc.perform(post("/api/groups/preview")
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inviteCode\":\"" + group.getInviteCode().toLowerCase() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("L3 Génie logiciel"))
                .andExpect(jsonPath("$.memberCount").value(1))
                .andExpect(jsonPath("$.alreadyMember").value(false))
                .andExpect(jsonPath("$.inviteCode").doesNotExist());
    }

    @Test
    @DisplayName("a preview does not join, and says so once the student is a member")
    void previewDoesNotJoin() throws Exception {
        String body = "{\"inviteCode\":\"" + group.getInviteCode() + "\"}";
        mockMvc.perform(post("/api/groups/preview").header("Authorization", bearer(student))
                .contentType(MediaType.APPLICATION_JSON).content(body));

        assertThat(groupService.listMyGroups(student.getId())).isEmpty();

        join(student);
        mockMvc.perform(post("/api/groups/preview").header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.alreadyMember").value(true))
                .andExpect(jsonPath("$.memberCount").value(2));
    }

    @Test
    @DisplayName("an unknown code is a 404")
    void previewUnknownCode() throws Exception {
        mockMvc.perform(post("/api/groups/preview")
                        .header("Authorization", bearer(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inviteCode\":\"NOPE1234\"}"))
                .andExpect(status().isNotFound());
    }

    // ── Add by e-mail ─────────────────────────────────────────

    private org.springframework.test.web.servlet.ResultActions addByEmail(User as, String email)
            throws Exception {
        return mockMvc.perform(post("/api/groups/" + group.getId() + "/members")
                .header("Authorization", bearer(as))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\"}"));
    }

    @Test
    @DisplayName("an admin adds a verified account by e-mail")
    void adminAddsByEmail() throws Exception {
        addByEmail(admin, student.getEmail().toUpperCase())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(student.getId().toString()))
                .andExpect(jsonPath("$.role").value("MEMBER"));

        mockMvc.perform(get("/api/groups/" + group.getId() + "/members")
                        .header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    @DisplayName("a member who is not an admin cannot add anyone")
    void memberCannotAdd() throws Exception {
        join(student);
        User other = user("other", true);

        addByEmail(student, other.getEmail()).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("an unverified account cannot be put in a group")
    void unverifiedCannotBeAdded() throws Exception {
        User unverified = user("unverified", false);

        addByEmail(admin, unverified.getEmail())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("code d'invitation")));
    }

    @Test
    @DisplayName("adding someone already in the group is a conflict")
    void alreadyMember() throws Exception {
        join(student);
        addByEmail(admin, student.getEmail()).andExpect(status().isConflict());
    }

    // ── Activity ──────────────────────────────────────────────

    @Test
    @DisplayName("the feed merges chat, arrivals, shared notes and documents, newest first")
    void activityFeed() throws Exception {
        join(student);
        SendMessageRequest message = new SendMessageRequest();
        message.setGroupId(group.getId());
        message.setContent("Quelqu'un a compris les jointures ?");
        chatService.send(student, message);
        notes.save(Note.builder().author(student).groupId(group.getId())
                .title("Fiche SQL").content("…").sharedWithGroup(true).deleted(false)
                .createdAt(Instant.now()).updatedAt(Instant.now()).build());
        notes.save(Note.builder().author(student).groupId(group.getId())
                .title("Brouillon perso").content("…").sharedWithGroup(false).deleted(false)
                .createdAt(Instant.now()).updatedAt(Instant.now()).build());
        documents.save(Document.builder().uploadedBy(admin).groupId(group.getId())
                .filename("annales-2025.pdf").contentType("application/pdf")
                .storageKey("test/" + UUID.randomUUID()).fileSize(10)
                .uploadedAt(Instant.now()).build());

        String body = mockMvc.perform(get("/api/groups/" + group.getId() + "/activity")
                        .header("Authorization", bearer(student)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode feed = json.readTree(body);

        List<String> types = new ArrayList<>();
        List<String> titles = new ArrayList<>();
        feed.forEach(a -> { types.add(a.get("type").asText()); titles.add(a.get("title").asText()); });

        assertThat(types).contains("CHAT", "MEMBER", "NOTE", "DOCUMENT");
        assertThat(titles)
                .as("a note not shared with the group is not the group's business")
                .noneMatch(t -> t.contains("Brouillon perso"));

        List<Instant> times = new ArrayList<>();
        feed.forEach(a -> times.add(Instant.parse(a.get("at").asText())));
        assertThat(times).isSortedAccordingTo(java.util.Comparator.reverseOrder());
    }

    @Test
    @DisplayName("someone outside the group cannot read its feed")
    void activityRefusedToOutsiders() throws Exception {
        User outsider = user("outsider", true);

        mockMvc.perform(get("/api/groups/" + group.getId() + "/activity")
                        .header("Authorization", bearer(outsider)))
                .andExpect(status().isForbidden());
    }
}
