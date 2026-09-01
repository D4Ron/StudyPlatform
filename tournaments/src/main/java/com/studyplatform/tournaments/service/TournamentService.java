package com.studyplatform.tournaments.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.core.spi.StudyGroupLookup;
import com.studyplatform.tournaments.code.CodeRunner;
import com.studyplatform.tournaments.dto.*;
import com.studyplatform.tournaments.entity.*;
import com.studyplatform.tournaments.enums.*;
import com.studyplatform.tournaments.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

/**
 * Everything a tournament does.
 *
 * <p>Two rules run through all of it and are worth stating once.
 *
 * <p><b>Answers are never sent to entrants.</b> A question's payload holds its correct
 * answer, so every read path that serves a participant strips it. Getting this wrong
 * would not fail loudly — it would quietly hand out the answer key.
 *
 * <p><b>Submissions are append-only.</b> One answer per question per participant,
 * enforced by a unique constraint as well as a check here, because a competition result
 * that can be rewritten is not a result.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TournamentService {

    private static final String TOKEN_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int INVITE_TOKEN_LENGTH = 10;
    private static final int TEAM_CODE_LENGTH = 6;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Fields that reveal the answer, stripped from anything an entrant sees. */
    private static final List<String> ANSWER_FIELDS =
            List.of("correctAnswer", "isTrue", "expectedOutput", "testCases", "sampleAnswer",
                    "explanation");

    private final TournamentRepository tournamentRepository;
    private final TournamentParticipantRepository participantRepository;
    private final TournamentTeamRepository teamRepository;
    private final TournamentQuestionRepository questionRepository;
    private final TournamentSubmissionRepository submissionRepository;
    private final TournamentScorer scorer;
    private final CodeRunner codeRunner;
    private final StudyGroupLookup studyGroups;
    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper;

    // ── Discovery ─────────────────────────────────────────────

    /** Open tournaments plus any in groups the caller belongs to. */
    public List<TournamentResponse> listVisible(UUID userId) {
        List<TournamentStatus> visible =
                List.of(TournamentStatus.SCHEDULED, TournamentStatus.ONGOING,
                        TournamentStatus.COMPLETED);

        List<UUID> groupIds = studyGroups.findForMember(userId).stream()
                .map(StudyGroupLookup.GroupSummary::id)
                .toList();

        List<Tournament> found = new ArrayList<>(tournamentRepository.findPublic(visible));
        if (!groupIds.isEmpty()) {
            found.addAll(tournamentRepository.findForGroups(groupIds, visible));
        }

        return found.stream()
                .distinct()
                .map(t -> toResponse(t, userId))
                .toList();
    }

    /** Whether the caller belongs to any group at all — drives a UI hint. */
    public boolean hasGroupAccess(UUID userId) {
        return !studyGroups.findForMember(userId).isEmpty();
    }

    /** Tournaments the caller authored or entered. */
    public List<TournamentResponse> listMine(UUID userId) {
        Set<UUID> entered = new HashSet<>(participantRepository.findTournamentIdsForUser(userId));

        List<Tournament> mine = new ArrayList<>(tournamentRepository.findAuthoredBy(userId));
        entered.forEach(id -> tournamentRepository.findById(id).ifPresent(mine::add));

        return mine.stream().distinct().map(t -> toResponse(t, userId)).toList();
    }

    public TournamentResponse getById(UUID tournamentId, UUID userId) {
        Tournament tournament = require(tournamentId);
        requireVisibility(tournament, userId);
        return toResponse(tournament, userId);
    }

    /** Anyone holding the token may look, which is what makes it shareable. */
    public TournamentResponse getByInviteToken(String token, UUID userId) {
        Tournament tournament = tournamentRepository.findByInviteToken(token)
                .orElseThrow(() -> ApiException.notFound("That invite link is not valid."));
        return toResponse(tournament, userId);
    }

    // ── Authoring ─────────────────────────────────────────────

    @Transactional
    public TournamentResponse create(User author, CreateTournamentRequest request) {
        if (request.getGroupId() != null) {
            studyGroups.requireMembership(author.getId(), request.getGroupId());
        }
        if (request.getStartDate() != null && request.getEndDate() != null
                && request.getEndDate().isBefore(request.getStartDate())) {
            throw ApiException.badRequest("The end time must be after the start time.");
        }

        Tournament tournament = Tournament.builder()
                .createdBy(author)
                .title(request.getTitle())
                .description(request.getDescription())
                .topic(request.getTopic())
                .groupId(request.getGroupId())
                .teamsAllowed(request.isTeamsAllowed())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .inviteToken(uniqueInviteToken())
                .status(TournamentStatus.DRAFT)
                .build();

        tournament = tournamentRepository.save(tournament);
        log.info("Tournament '{}' created by {}", tournament.getTitle(), author.getEmail());
        return toResponse(tournament, author.getId());
    }

    @Transactional
    public TournamentQuestionResponse addQuestion(UUID tournamentId, UUID userId,
                                                  AddQuestionRequest request) {
        Tournament tournament = requireAuthor(tournamentId, userId);

        if (tournament.getStatus() != TournamentStatus.DRAFT) {
            throw ApiException.badRequest(
                    "Questions can only be changed while the tournament is a draft.");
        }

        TournamentQuestionType type = parseType(request.getType());

        if (type == TournamentQuestionType.CODE_CHALLENGE) {
            validateCodeChallenge(request.getPayload());
        }

        TournamentQuestion question = questionRepository.save(TournamentQuestion.builder()
                .tournament(tournament)
                .type(type)
                .payload(request.getPayload().toString())
                .points(request.getPoints())
                .position(request.getPosition())
                .build());

        return toAuthorQuestion(question);
    }

    @Transactional
    public void deleteQuestion(UUID tournamentId, UUID questionId, UUID userId) {
        Tournament tournament = requireAuthor(tournamentId, userId);

        if (tournament.getStatus() != TournamentStatus.DRAFT) {
            throw ApiException.badRequest(
                    "Questions can only be changed while the tournament is a draft.");
        }

        TournamentQuestion question = questionRepository.findById(questionId)
                .orElseThrow(() -> ApiException.notFound("Question not found"));

        if (!question.getTournament().getId().equals(tournamentId)) {
            throw ApiException.badRequest("That question belongs to another tournament.");
        }

        questionRepository.delete(question);
    }

    @Transactional
    public TournamentResponse publish(UUID tournamentId, UUID userId) {
        Tournament tournament = requireAuthor(tournamentId, userId);

        if (questionRepository.countByTournamentId(tournamentId) == 0) {
            throw ApiException.badRequest("Add at least one question before publishing.");
        }

        tournament.setStatus(TournamentStatus.SCHEDULED);
        return toResponse(tournamentRepository.save(tournament), userId);
    }

    @Transactional
    public TournamentResponse start(UUID tournamentId, UUID userId) {
        Tournament tournament = requireAuthor(tournamentId, userId);

        if (tournament.getStatus() != TournamentStatus.SCHEDULED) {
            throw ApiException.badRequest("Only a published tournament can be started.");
        }

        tournament.setStatus(TournamentStatus.ONGOING);
        if (tournament.getStartDate() == null) {
            tournament.setStartDate(Instant.now());
        }

        tournament = tournamentRepository.save(tournament);
        broadcastLeaderboard(tournamentId);
        return toResponse(tournament, userId);
    }

    @Transactional
    public TournamentResponse end(UUID tournamentId, UUID userId) {
        Tournament tournament = requireAuthor(tournamentId, userId);

        tournament.setStatus(TournamentStatus.COMPLETED);
        if (tournament.getEndDate() == null) {
            tournament.setEndDate(Instant.now());
        }

        tournament = tournamentRepository.save(tournament);
        broadcastLeaderboard(tournamentId);
        return toResponse(tournament, userId);
    }

    @Transactional
    public TournamentResponse updateDates(UUID tournamentId, UUID userId,
                                          UpdateDatesRequest request) {
        Tournament tournament = requireAuthor(tournamentId, userId);

        if (request.getStartDate() != null && request.getEndDate() != null
                && request.getEndDate().isBefore(request.getStartDate())) {
            throw ApiException.badRequest("The end time must be after the start time.");
        }

        tournament.setStartDate(request.getStartDate());
        tournament.setEndDate(request.getEndDate());
        return toResponse(tournamentRepository.save(tournament), userId);
    }

    /**
     * Cancels rather than deletes. Entrants have already spent time on it, and a
     * tournament that vanishes is indistinguishable from one that never existed.
     */
    @Transactional
    public void withdraw(UUID tournamentId, UUID userId) {
        Tournament tournament = requireAuthor(tournamentId, userId);
        tournament.setStatus(TournamentStatus.CANCELLED);
        tournamentRepository.save(tournament);
        broadcastLeaderboard(tournamentId);
    }

    // ── Entering ──────────────────────────────────────────────

    @Transactional
    public void joinSolo(UUID tournamentId, User user) {
        Tournament tournament = require(tournamentId);
        requireVisibility(tournament, user.getId());

        if (tournament.getStatus() == TournamentStatus.DRAFT
                || tournament.getStatus() == TournamentStatus.CANCELLED) {
            throw ApiException.badRequest("This tournament is not open to entries.");
        }
        if (participantRepository.existsByTournamentIdAndUserId(tournamentId, user.getId())) {
            throw ApiException.conflict("You have already joined this tournament.");
        }

        participantRepository.save(TournamentParticipant.builder()
                .tournament(tournament)
                .user(user)
                .build());

        broadcastLeaderboard(tournamentId);
    }

    @Transactional
    public TeamResponse createTeam(UUID tournamentId, User user, CreateTeamRequest request) {
        Tournament tournament = require(tournamentId);
        requireVisibility(tournament, user.getId());

        if (!tournament.isTeamsAllowed()) {
            throw ApiException.badRequest("This tournament is solo only.");
        }

        TournamentTeam team = teamRepository.save(TournamentTeam.builder()
                .tournament(tournament)
                .name(request.getName())
                .joinCode(uniqueTeamCode())
                .captainId(user.getId())
                .build());

        // The captain is a participant like anyone else, just the first one.
        TournamentParticipant participant = participantRepository
                .findByTournamentIdAndUserId(tournamentId, user.getId())
                .orElseGet(() -> TournamentParticipant.builder()
                        .tournament(tournament)
                        .user(user)
                        .build());
        participant.setTeam(team);
        participantRepository.save(participant);

        broadcastLeaderboard(tournamentId);
        return toTeam(team, 1);
    }

    @Transactional
    public TeamResponse joinTeamByCode(String joinCode, User user) {
        TournamentTeam team = teamRepository.findByJoinCode(joinCode.trim().toUpperCase())
                .orElseThrow(() -> ApiException.notFound("That team code is not valid."));

        Tournament tournament = team.getTournament();
        requireVisibility(tournament, user.getId());

        TournamentParticipant participant = participantRepository
                .findByTournamentIdAndUserId(tournament.getId(), user.getId())
                .orElseGet(() -> TournamentParticipant.builder()
                        .tournament(tournament)
                        .user(user)
                        .build());

        if (participant.getTeam() != null && !participant.getTeam().getId().equals(team.getId())) {
            throw ApiException.conflict("You are already in another team for this tournament.");
        }

        participant.setTeam(team);
        participantRepository.save(participant);

        broadcastLeaderboard(tournament.getId());
        return toTeam(team, (int) participantRepository.countByTeamId(team.getId()));
    }

    // ── Competing ─────────────────────────────────────────────

    /** Questions for an entrant, with every answer field removed. */
    public List<TournamentQuestionResponse> getQuestions(UUID tournamentId, UUID userId) {
        Tournament tournament = require(tournamentId);
        TournamentParticipant participant = requireParticipant(tournamentId, userId);

        if (tournament.getStatus() == TournamentStatus.DRAFT) {
            throw ApiException.badRequest("This tournament has not started yet.");
        }

        Set<UUID> answered = submissionRepository.findForParticipant(participant.getId()).stream()
                .map(s -> s.getQuestion().getId())
                .collect(java.util.stream.Collectors.toSet());

        return questionRepository.findOrdered(tournamentId).stream()
                .map(question -> TournamentQuestionResponse.builder()
                        .id(question.getId())
                        .type(question.getType().name())
                        .payload(withoutAnswers(question.getPayload()))
                        .points(question.getPoints())
                        .position(question.getPosition())
                        .answered(answered.contains(question.getId()))
                        .build())
                .toList();
    }

    @Transactional
    public SubmissionResponse submit(UUID tournamentId, UUID userId, SubmitAnswerRequest request) {
        Tournament tournament = require(tournamentId);
        TournamentParticipant participant = requireParticipant(tournamentId, userId);

        if (!tournament.isAcceptingSubmissions()) {
            throw ApiException.badRequest("This tournament is not accepting answers right now.");
        }

        TournamentQuestion question = questionRepository.findById(request.getQuestionId())
                .orElseThrow(() -> ApiException.notFound("Question not found"));

        if (!question.getTournament().getId().equals(tournamentId)) {
            throw ApiException.badRequest("That question belongs to another tournament.");
        }

        // Append-only: a second answer is refused, never allowed to replace the first.
        if (submissionRepository.existsByParticipantIdAndQuestionId(
                participant.getId(), question.getId())) {
            throw ApiException.conflict("You have already answered this question.");
        }

        TournamentScorer.Outcome outcome =
                scorer.score(question, request.getAnswer(), payloadOf(question));

        TournamentSubmission submission = submissionRepository.save(TournamentSubmission.builder()
                .participant(participant)
                .question(question)
                .answer(request.getAnswer())
                .score(outcome.score())
                .status(outcome.status())
                .feedback(outcome.feedback())
                .scoredAt(outcome.status() == SubmissionStatus.SCORED ? Instant.now() : null)
                .build());

        if (participant.getStatus() == ParticipantStatus.REGISTERED) {
            participant.setStatus(ParticipantStatus.ACTIVE);
            participantRepository.save(participant);
        }

        broadcastLeaderboard(tournamentId);

        return SubmissionResponse.builder()
                .id(submission.getId())
                .questionId(question.getId())
                .status(submission.getStatus().name())
                .score(submission.getScore())
                .feedback(submission.getFeedback())
                .submittedAt(submission.getSubmittedAt())
                .build();
    }

    /**
     * Runs code without recording anything.
     *
     * <p>Deliberately separate from {@link #submit}: an entrant needs to iterate, and
     * conflating a trial run with an answer would make the append-only rule unusable.
     */
    public RunCodeResponse runCode(UUID tournamentId, UUID userId, RunCodeRequest request) {
        Tournament tournament = require(tournamentId);
        requireParticipant(tournamentId, userId);

        if (!tournament.isAcceptingSubmissions()) {
            throw ApiException.badRequest("This tournament is not running right now.");
        }
        if (!codeRunner.isEnabled()) {
            return RunCodeResponse.builder()
                    .executed(false)
                    .error("Running code is not enabled on this deployment.")
                    .build();
        }

        TournamentQuestion question = questionRepository.findById(request.getQuestionId())
                .orElseThrow(() -> ApiException.notFound("Question not found"));

        if (!question.getTournament().getId().equals(tournamentId)) {
            throw ApiException.badRequest("That question belongs to another tournament.");
        }
        if (question.getType() != TournamentQuestionType.CODE_CHALLENGE) {
            throw ApiException.badRequest("That question is not a code challenge.");
        }

        JsonNode payload = payloadOf(question);
        List<CodeRunner.TestCase> cases = new ArrayList<>();
        for (JsonNode node : payload.path("testCases")) {
            cases.add(new CodeRunner.TestCase(
                    node.path("input").asText(""), node.path("expected").asText("")));
        }

        CodeRunner.Result result = codeRunner.run(
                payload.path("language").asText("java"), request.getCode(), cases);

        return RunCodeResponse.builder()
                .executed(!result.isError())
                .passed(result.passed())
                .total(result.total())
                .output(result.output())
                .error(result.error())
                .build();
    }

    // ── Leaderboard ───────────────────────────────────────────

    public List<LeaderboardEntryResponse> leaderboard(UUID tournamentId, UUID userId) {
        Tournament tournament = require(tournamentId);
        requireVisibility(tournament, userId);
        return buildLeaderboard(tournamentId);
    }

    private List<LeaderboardEntryResponse> buildLeaderboard(UUID tournamentId) {
        // One aggregate query rather than one per entrant.
        Map<UUID, int[]> totals = new HashMap<>();
        for (Object[] row : submissionRepository.scoresByParticipant(tournamentId)) {
            totals.put((UUID) row[0],
                    new int[]{((Number) row[1]).intValue(), ((Number) row[2]).intValue()});
        }

        List<LeaderboardEntryResponse> rows = participantRepository
                .findForLeaderboard(tournamentId).stream()
                .filter(TournamentParticipant::isRanked)
                .map(participant -> {
                    int[] totalAndCount = totals.getOrDefault(participant.getId(), new int[]{0, 0});
                    return LeaderboardEntryResponse.builder()
                            .participantId(participant.getId())
                            .userId(participant.getUser().getId())
                            .displayName(participant.getUser().getFullName())
                            .teamId(participant.getTeam() != null
                                    ? participant.getTeam().getId() : null)
                            .teamName(participant.getTeam() != null
                                    ? participant.getTeam().getName() : null)
                            .score(totalAndCount[0])
                            .answered(totalAndCount[1])
                            .build();
                })
                .sorted(Comparator.comparingInt(LeaderboardEntryResponse::getScore).reversed())
                .toList();

        // Ranks assigned after sorting so equal scores share a position.
        int rank = 0;
        int previousScore = Integer.MIN_VALUE;
        for (int i = 0; i < rows.size(); i++) {
            LeaderboardEntryResponse row = rows.get(i);
            if (row.getScore() != previousScore) {
                rank = i + 1;
                previousScore = row.getScore();
            }
            row.setRank(rank);
        }

        return rows;
    }

    private void broadcastLeaderboard(UUID tournamentId) {
        try {
            messagingTemplate.convertAndSend(
                    "/topic/tournament/" + tournamentId + "/leaderboard",
                    buildLeaderboard(tournamentId));
        } catch (Exception e) {
            // The board is readable over HTTP regardless; a broker hiccup must not
            // fail the submission that triggered it.
            log.warn("Could not broadcast leaderboard for {}: {}", tournamentId, e.getMessage());
        }
    }

    // ── Helpers ───────────────────────────────────────────────

    private Tournament require(UUID tournamentId) {
        return tournamentRepository.findById(tournamentId)
                .orElseThrow(() -> ApiException.notFound("Tournament not found"));
    }

    private Tournament requireAuthor(UUID tournamentId, UUID userId) {
        Tournament tournament = require(tournamentId);
        if (!tournament.getCreatedBy().getId().equals(userId)) {
            throw ApiException.forbidden("Only the organiser can change this tournament.");
        }
        return tournament;
    }

    private TournamentParticipant requireParticipant(UUID tournamentId, UUID userId) {
        return participantRepository.findByTournamentIdAndUserId(tournamentId, userId)
                .orElseThrow(() -> ApiException.forbidden(
                        "Join this tournament before taking part."));
    }

    /** A group-scoped tournament is only visible to that group. */
    private void requireVisibility(Tournament tournament, UUID userId) {
        if (tournament.getGroupId() != null
                && !tournament.getCreatedBy().getId().equals(userId)) {
            studyGroups.requireMembership(userId, tournament.getGroupId());
        }
    }

    private TournamentQuestionType parseType(String value) {
        try {
            return TournamentQuestionType.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Unknown question type: " + value);
        }
    }

    private void validateCodeChallenge(JsonNode payload) {
        if (payload.path("testCases").isEmpty()) {
            throw ApiException.badRequest(
                    "A code challenge needs at least one test case to score against.");
        }
        if (payload.path("language").asText("").isBlank()) {
            throw ApiException.badRequest("A code challenge needs a language.");
        }
    }

    private JsonNode payloadOf(TournamentQuestion question) {
        try {
            return objectMapper.readTree(question.getPayload());
        } catch (Exception e) {
            log.error("Unreadable payload on question {}", question.getId(), e);
            throw ApiException.badRequest("This question is malformed and cannot be answered.");
        }
    }

    /**
     * Removes every field that would give the answer away.
     *
     * <p>A denylist is the wrong shape in general, but here the payload is
     * author-authored free-form JSON that the editor may extend, and stripping known
     * answer fields is what keeps new payload keys visible rather than silently
     * dropped. The list must grow whenever the authoring screen adds an answer field.
     */
    private JsonNode withoutAnswers(String rawPayload) {
        try {
            JsonNode node = objectMapper.readTree(rawPayload);
            if (node instanceof ObjectNode object) {
                ANSWER_FIELDS.forEach(object::remove);
            }
            return node;
        } catch (Exception e) {
            log.error("Unreadable question payload", e);
            return objectMapper.createObjectNode();
        }
    }

    private String uniqueInviteToken() {
        String token;
        do {
            token = randomToken(INVITE_TOKEN_LENGTH);
        } while (tournamentRepository.existsByInviteToken(token));
        return token;
    }

    private String uniqueTeamCode() {
        String code;
        do {
            code = randomToken(TEAM_CODE_LENGTH);
        } while (teamRepository.existsByJoinCode(code));
        return code;
    }

    /** Alphabet excludes characters people misread when typing a code aloud. */
    private String randomToken(int length) {
        StringBuilder token = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            token.append(TOKEN_ALPHABET.charAt(RANDOM.nextInt(TOKEN_ALPHABET.length())));
        }
        return token.toString();
    }

    private TournamentResponse toResponse(Tournament tournament, UUID userId) {
        return TournamentResponse.builder()
                .id(tournament.getId())
                .title(tournament.getTitle())
                .description(tournament.getDescription())
                .topic(tournament.getTopic())
                .status(tournament.getStatus().name())
                .groupId(tournament.getGroupId())
                .teamsAllowed(tournament.isTeamsAllowed())
                .inviteToken(tournament.getCreatedBy().getId().equals(userId)
                        ? tournament.getInviteToken() : null)
                .startDate(tournament.getStartDate())
                .endDate(tournament.getEndDate())
                .questionCount((int) questionRepository.countByTournamentId(tournament.getId()))
                .participantCount(participantRepository
                        .findForLeaderboard(tournament.getId()).size())
                .createdByName(tournament.getCreatedBy().getFullName())
                .joined(participantRepository
                        .existsByTournamentIdAndUserId(tournament.getId(), userId))
                .createdAt(tournament.getCreatedAt())
                .build();
    }

    private TournamentQuestionResponse toAuthorQuestion(TournamentQuestion question) {
        return TournamentQuestionResponse.builder()
                .id(question.getId())
                .type(question.getType().name())
                .payload(payloadOf(question))
                .points(question.getPoints())
                .position(question.getPosition())
                .answered(false)
                .build();
    }

    private TeamResponse toTeam(TournamentTeam team, int memberCount) {
        return TeamResponse.builder()
                .id(team.getId())
                .name(team.getName())
                .joinCode(team.getJoinCode())
                .captainId(team.getCaptainId())
                .memberCount(memberCount)
                .build();
    }
}
