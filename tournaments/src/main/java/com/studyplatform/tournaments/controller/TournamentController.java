package com.studyplatform.tournaments.controller;

import com.studyplatform.core.security.CurrentUser;
import com.studyplatform.core.security.UserPrincipal;
import com.studyplatform.tournaments.dto.*;
import com.studyplatform.tournaments.service.TournamentService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The tournament API.
 *
 * <p>Every route here is one the web client was already calling before any of this
 * existed — the paths and shapes come from {@code core/services/tournament_service.ts}
 * rather than being invented, so the existing screens work without changes.
 *
 * <p>Live standings arrive over {@code /topic/tournament/{id}/leaderboard}; this
 * endpoint set is what the page uses to load and to act.
 */
@RestController
@RequestMapping("/api/tournaments")
@RequiredArgsConstructor
@Tag(name = "Tournaments", description = "Timed competitions, solo or in teams")
public class TournamentController {

    private final TournamentService tournamentService;

    // ── Discovery ─────────────────────────────────────────────

    @GetMapping
    public ResponseEntity<List<TournamentResponse>> listVisible(
            @CurrentUser UserPrincipal principal) {
        return ResponseEntity.ok(tournamentService.listVisible(principal.getId()));
    }

    @GetMapping("/group-access")
    public ResponseEntity<Map<String, Boolean>> hasGroupAccess(
            @CurrentUser UserPrincipal principal) {
        return ResponseEntity.ok(
                Map.of("hasAccess", tournamentService.hasGroupAccess(principal.getId())));
    }

    @GetMapping("/mine")
    public ResponseEntity<List<TournamentResponse>> listMine(
            @CurrentUser UserPrincipal principal) {
        return ResponseEntity.ok(tournamentService.listMine(principal.getId()));
    }

    @GetMapping("/{tournamentId}")
    public ResponseEntity<TournamentResponse> getById(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID tournamentId) {
        return ResponseEntity.ok(tournamentService.getById(tournamentId, principal.getId()));
    }

    @GetMapping("/invite/{token}")
    public ResponseEntity<TournamentResponse> getByInvite(
            @CurrentUser UserPrincipal principal,
            @PathVariable String token) {
        return ResponseEntity.ok(
                tournamentService.getByInviteToken(token, principal.getId()));
    }

    // ── Entering ──────────────────────────────────────────────

    @PostMapping("/{tournamentId}/join")
    public ResponseEntity<Void> joinSolo(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID tournamentId) {
        tournamentService.joinSolo(tournamentId, principal.getUser());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{tournamentId}/teams")
    public ResponseEntity<TeamResponse> createTeam(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID tournamentId,
            @Valid @RequestBody CreateTeamRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(tournamentService.createTeam(tournamentId, principal.getUser(), request));
    }

    @PostMapping("/teams/join/{code}")
    public ResponseEntity<TeamResponse> joinTeam(
            @CurrentUser UserPrincipal principal,
            @PathVariable String code) {
        return ResponseEntity.ok(
                tournamentService.joinTeamByCode(code, principal.getUser()));
    }

    // ── Competing ─────────────────────────────────────────────

    /** Answers are stripped from these payloads — see {@code TournamentService}. */
    @GetMapping("/{tournamentId}/questions")
    public ResponseEntity<List<TournamentQuestionResponse>> getQuestions(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID tournamentId) {
        return ResponseEntity.ok(
                tournamentService.getQuestions(tournamentId, principal.getId()));
    }

    @PostMapping("/{tournamentId}/submit")
    public ResponseEntity<SubmissionResponse> submit(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID tournamentId,
            @Valid @RequestBody SubmitAnswerRequest request) {
        return ResponseEntity.ok(
                tournamentService.submit(tournamentId, principal.getId(), request));
    }

    /** Trial run of a code answer. Produces no submission and no score. */
    @PostMapping("/{tournamentId}/run")
    public ResponseEntity<RunCodeResponse> runCode(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID tournamentId,
            @Valid @RequestBody RunCodeRequest request) {
        return ResponseEntity.ok(
                tournamentService.runCode(tournamentId, principal.getId(), request));
    }

    @GetMapping("/{tournamentId}/leaderboard")
    public ResponseEntity<List<LeaderboardEntryResponse>> leaderboard(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID tournamentId) {
        return ResponseEntity.ok(
                tournamentService.leaderboard(tournamentId, principal.getId()));
    }

    // ── Authoring ─────────────────────────────────────────────

    @PostMapping
    public ResponseEntity<TournamentResponse> create(
            @CurrentUser UserPrincipal principal,
            @Valid @RequestBody CreateTournamentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(tournamentService.create(principal.getUser(), request));
    }

    @PostMapping("/{tournamentId}/questions")
    public ResponseEntity<TournamentQuestionResponse> addQuestion(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID tournamentId,
            @Valid @RequestBody AddQuestionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(tournamentService.addQuestion(tournamentId, principal.getId(), request));
    }

    @DeleteMapping("/{tournamentId}/questions/{questionId}")
    public ResponseEntity<Void> deleteQuestion(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID tournamentId,
            @PathVariable UUID questionId) {
        tournamentService.deleteQuestion(tournamentId, questionId, principal.getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{tournamentId}/publish")
    public ResponseEntity<TournamentResponse> publish(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID tournamentId) {
        return ResponseEntity.ok(tournamentService.publish(tournamentId, principal.getId()));
    }

    @PostMapping("/{tournamentId}/start")
    public ResponseEntity<TournamentResponse> start(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID tournamentId) {
        return ResponseEntity.ok(tournamentService.start(tournamentId, principal.getId()));
    }

    @PostMapping("/{tournamentId}/end")
    public ResponseEntity<TournamentResponse> end(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID tournamentId) {
        return ResponseEntity.ok(tournamentService.end(tournamentId, principal.getId()));
    }

    @PatchMapping("/{tournamentId}/dates")
    public ResponseEntity<TournamentResponse> updateDates(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID tournamentId,
            @RequestBody UpdateDatesRequest request) {
        return ResponseEntity.ok(
                tournamentService.updateDates(tournamentId, principal.getId(), request));
    }

    /** Cancels the tournament. Entrants keep their history rather than losing it. */
    @DeleteMapping("/{tournamentId}")
    public ResponseEntity<Void> withdraw(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID tournamentId) {
        tournamentService.withdraw(tournamentId, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
