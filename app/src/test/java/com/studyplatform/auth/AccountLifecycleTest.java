package com.studyplatform.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.service.OtpService;
import com.studyplatform.groups.dto.group.CreateGroupRequest;
import com.studyplatform.groups.dto.group.GroupResponse;
import com.studyplatform.groups.dto.group.JoinGroupRequest;
import com.studyplatform.groups.repository.StudyGroupRepository;
import com.studyplatform.groups.service.GroupService;
import com.studyplatform.study.entity.Note;
import com.studyplatform.study.repository.NoteRepository;
import com.studyplatform.support.AbstractIntegrationTest;
import com.studyplatform.support.RecordingEmailConfiguration.RecordingEmailSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Password reset, password change, account deletion — and the session revocation all
 * three depend on.
 *
 * <p>Each of these had a button with nothing behind it. The tests are mostly about what
 * must stop working afterwards, because that is the part that failed silently: a changed
 * password used to leave every old session alive for up to a week.
 */
class AccountLifecycleTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "ancien-mot-de-passe";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;
    @Autowired private RecordingEmailSender mail;
    @Autowired private OtpService otpService;
    @Autowired private GroupService groupService;
    @Autowired private StudyGroupRepository groups;
    @Autowired private NoteRepository notes;

    private User user;

    @BeforeEach
    void setUp() throws InterruptedException {
        mail.clear();
        user = users.save(User.builder()
                .email("kafui-" + UUID.randomUUID() + "@example.com")
                .passwordHash(encoder.encode(PASSWORD))
                .firstName("Kafui").lastName("Adjo")
                .accountType(AccountType.STUDENT).emailVerified(true).build());
    }

    // ── helpers ───────────────────────────────────────────────

    private ResultActions postJson(String path, String token, String body) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON).content(body);
        if (token != null) request.header("Authorization", "Bearer " + token);
        return mockMvc.perform(request);
    }

    private JsonNode login(String email, String password) throws Exception {
        String body = postJson("/api/auth/login", null,
                "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    private ResultActions me(String accessToken) throws Exception {
        return mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + accessToken));
    }

    /** Tokens carry whole seconds; wait so the revocation falls strictly after the old one. */
    private void nextSecond() throws InterruptedException {
        Thread.sleep(1100);
    }

    // ── reset ─────────────────────────────────────────────────

    @Test
    @DisplayName("asking to reset an unknown address answers the same and sends nothing")
    void resetRevealsNothing() throws Exception {
        postJson("/api/auth/reset-password", null, "{\"email\":\"personne@example.com\"}")
                .andExpect(status().isOk());

        assertThat(mail.countTo("personne@example.com")).isZero();
    }

    @Test
    @DisplayName("a reset sets the new password, ends old sessions, and signs the user in")
    void resetFlow() throws Exception {
        String oldAccess = login(user.getEmail(), PASSWORD).get("accessToken").asText();
        nextSecond();

        postJson("/api/auth/reset-password", null, "{\"email\":\"" + user.getEmail() + "\"}")
                .andExpect(status().isOk());
        String code = mail.latestCodeFor(user.getEmail());

        String body = postJson("/api/auth/reset-password/confirm", null,
                "{\"email\":\"%s\",\"code\":\"%s\",\"newPassword\":\"nouveau-mot-de-passe\"}"
                        .formatted(user.getEmail(), code))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String freshAccess = json.readTree(body).get("accessToken").asText();

        me(oldAccess).andExpect(status().isUnauthorized());
        me(freshAccess).andExpect(status().isOk());
        login(user.getEmail(), "nouveau-mot-de-passe");
        postJson("/api/auth/login", null,
                "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(user.getEmail(), PASSWORD))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("an e-mail verification code cannot be used to reset a password")
    void codesKeepToTheirPurpose() throws Exception {
        otpService.issue(user);   // a verification code
        String verificationCode = mail.latestCodeFor(user.getEmail());

        postJson("/api/auth/reset-password/confirm", null,
                "{\"email\":\"%s\",\"code\":\"%s\",\"newPassword\":\"nouveau-mot-de-passe\"}"
                        .formatted(user.getEmail(), verificationCode))
                .andExpect(status().isBadRequest());
    }

    // ── change ────────────────────────────────────────────────

    @Test
    @DisplayName("the current password is required to change it")
    void changeNeedsCurrentPassword() throws Exception {
        String access = login(user.getEmail(), PASSWORD).get("accessToken").asText();

        postJson("/api/users/me/password", access,
                "{\"currentPassword\":\"faux\",\"newPassword\":\"nouveau-mot-de-passe\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("changing the password signs out other sessions, refresh tokens included")
    void changeRevokesOtherSessions() throws Exception {
        JsonNode old = login(user.getEmail(), PASSWORD);
        nextSecond();

        String body = postJson("/api/users/me/password", old.get("accessToken").asText(),
                "{\"currentPassword\":\"%s\",\"newPassword\":\"nouveau-mot-de-passe\"}".formatted(PASSWORD))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String fresh = json.readTree(body).get("accessToken").asText();

        me(old.get("accessToken").asText()).andExpect(status().isUnauthorized());
        postJson("/api/auth/refresh", null,
                "{\"refreshToken\":\"" + old.get("refreshToken").asText() + "\"}")
                .andExpect(status().isUnauthorized());
        me(fresh).andExpect(status().isOk());
    }

    @Test
    @DisplayName("a refresh token is not accepted as an access token")
    void refreshTokenIsNotAnAccessToken() throws Exception {
        JsonNode session = login(user.getEmail(), PASSWORD);
        me(session.get("refreshToken").asText()).andExpect(status().isUnauthorized());
    }

    // ── deletion ──────────────────────────────────────────────

    @Test
    @DisplayName("a deleted account is anonymised, signed out, and cannot sign in again")
    void deletion() throws Exception {
        String access = login(user.getEmail(), PASSWORD).get("accessToken").asText();
        String email = user.getEmail();
        Note privateNote = notes.save(Note.builder().author(user).title("Journal")
                .content("personnel").sharedWithGroup(false).deleted(false)
                .createdAt(Instant.now()).updatedAt(Instant.now()).build());

        mockMvc.perform(delete("/api/users/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isNoContent());

        User after = users.findById(user.getId()).orElseThrow();
        assertThat(after.isDeleted()).isTrue();
        assertThat(after.getEmail()).doesNotContain(email);
        assertThat(after.getFullName()).isEqualTo("Compte supprimé");
        assertThat(after.getPasswordHash()).isNull();

        me(access).andExpect(status().isUnauthorized());
        postJson("/api/auth/login", null,
                "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD))
                .andExpect(status().isUnauthorized());
        assertThat(notes.findById(privateNote.getId()))
                .as("private free text is where personal details end up")
                .isEmpty();
    }

    @Test
    @DisplayName("the only admin of a group others use is asked to hand it over first")
    void soleAdminMustHandOver() throws Exception {
        CreateGroupRequest create = new CreateGroupRequest();
        create.setName("Groupe de révision");
        GroupResponse group = groupService.create(user, create);
        User other = users.save(User.builder().email("o-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Esi").lastName("K")
                .accountType(AccountType.STUDENT).emailVerified(true).build());
        JoinGroupRequest join = new JoinGroupRequest();
        join.setInviteCode(group.getInviteCode());
        groupService.join(other, join);

        String access = login(user.getEmail(), PASSWORD).get("accessToken").asText();
        mockMvc.perform(delete("/api/users/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isConflict());

        assertThat(users.findById(user.getId()).orElseThrow().isDeleted())
                .as("a refusal changes nothing")
                .isFalse();
        me(access).andExpect(status().isOk());
    }

    @Test
    @DisplayName("a group whose last member is deleted goes with them")
    void lastMembersGroupIsRemoved() throws Exception {
        CreateGroupRequest create = new CreateGroupRequest();
        create.setName("Groupe solo");
        GroupResponse group = groupService.create(user, create);

        String access = login(user.getEmail(), PASSWORD).get("accessToken").asText();
        mockMvc.perform(delete("/api/users/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isNoContent());

        assertThat(groups.findById(group.getId())).isEmpty();
    }
}
