package com.studyplatform.core.controller;

import com.studyplatform.core.security.CurrentUser;
import com.studyplatform.core.security.UserPrincipal;
import com.studyplatform.core.sync.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

/**
 * The two endpoints an offline client needs.
 *
 * <p>Push drains the device's outbox; pull brings back everything that changed
 * elsewhere. Both report the server's clock as the cursor for next time — device clocks
 * drift, and a cursor taken from a fast client would silently skip records written in
 * the gap.
 */
@RestController
@RequestMapping("/api/sync")
@RequiredArgsConstructor
@Tag(name = "Sync", description = "Offline reconciliation for the mobile client")
public class SyncController {

    private final SyncService syncService;

    /**
     * Uploads local changes.
     *
     * <p>Always 200, even when individual operations fail: the outcome is per
     * operation, and a client needs to know which of its fifty changes landed rather
     * than being told the batch failed.
     */
    @PostMapping("/push")
    public ResponseEntity<SyncPushResponse> push(
            @CurrentUser UserPrincipal principal,
            @Valid @RequestBody SyncPushRequest request) {

        List<SyncResult> results =
                syncService.push(principal.getUser(), request.getOperations());

        return ResponseEntity.ok(SyncPushResponse.builder()
                .results(results)
                .serverTime(Instant.now())
                .build());
    }

    /**
     * Downloads changes since a cursor.
     *
     * @param since omitted on a first sync, which returns everything
     * @param types restrict to certain record types; omit for all
     */
    @GetMapping("/pull")
    public ResponseEntity<SyncPullResponse> pull(
            @CurrentUser UserPrincipal principal,
            @RequestParam(required = false) Instant since,
            @RequestParam(required = false) List<String> types,
            @RequestParam(required = false) Integer limit) {

        // Paged. A device offline for a month must not be handed a month of records in
        // one response - see SyncService.pull. The client follows `hasMore`.
        return ResponseEntity.ok(syncService.pull(principal.getUser(), since, types, limit));
    }
}
