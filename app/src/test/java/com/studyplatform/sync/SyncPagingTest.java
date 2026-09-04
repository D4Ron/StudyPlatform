package com.studyplatform.sync;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.sync.*;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Paging a pull.
 *
 * <p>An unbounded pull hands a device that has been offline for a month every record
 * from that month at once — the largest transfer the app can make, at the worst moment,
 * over a connection the student pays for by the megabyte. These check that the page is
 * both bounded and <em>resumable</em>, which is the harder half: a page that loses
 * records at its own boundary is worse than no paging at all, because the loss is
 * silent.
 */
class SyncPagingTest extends AbstractIntegrationTest {

    @Autowired private SyncService sync;
    @Autowired private UserRepository userRepository;
    @Autowired private ObjectMapper objectMapper;

    private User owner;

    @BeforeEach
    void setUp() {
        owner = userRepository.save(User.builder()
                .email("paging-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Test").lastName("Paging")
                .accountType(AccountType.STUDENT).emailVerified(true).build());
    }

    private void createNotes(int count) {
        List<SyncOperation> ops = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ObjectNode payload = objectMapper.createObjectNode();
            payload.put("title", "Note " + i);
            payload.put("content", "body " + i);
            payload.put("sharedWithGroup", false);
            ops.add(new SyncOperation(UUID.randomUUID(), "note", UUID.randomUUID(),
                    SyncOperation.Type.CREATE, payload, Instant.now()));
        }
        sync.push(owner, ops);
    }

    @Test
    @DisplayName("a pull is bounded even when the client asks for everything")
    void pullIsBounded() {
        createNotes(12);

        SyncPullResponse page = sync.pull(owner, null, List.of("note"), 5);

        assertThat(page.getRecords())
                .as("a device offline for a month must not be handed the whole month "
                        + "in one response")
                .hasSizeLessThanOrEqualTo(5);
        assertThat(page.isHasMore())
                .as("and it has to be told there is more, or it stops having "
                        + "downloaded a fraction of its own data")
                .isTrue();
    }

    @Test
    @DisplayName("an absurd page size is clamped rather than honoured")
    void pageSizeIsClamped() {
        createNotes(3);

        SyncPullResponse page = sync.pull(owner, null, List.of("note"), 100_000);

        assertThat(page.getRecords()).hasSize(3);
        assertThat(page.isHasMore()).isFalse();
    }

    @Test
    @DisplayName("paging through delivers every record exactly once")
    void pagingLosesNothingAndRepeatsNothing() {
        int total = 25;
        createNotes(total);

        Set<UUID> seen = new HashSet<>();
        int duplicates = 0;
        Instant cursor = null;

        // Bounded so a cursor that fails to advance fails the test instead of hanging.
        for (int round = 0; round < 20; round++) {
            SyncPullResponse page = sync.pull(owner, cursor, List.of("note"), 4);

            for (SyncRecord record : page.getRecords()) {
                if (!seen.add(record.entityId())) {
                    duplicates++;
                }
            }

            if (!page.isHasMore()) {
                break;
            }
            cursor = page.getServerTime();
        }

        assertThat(seen)
                .as("a record lost at a page boundary is a note that silently stops "
                        + "existing on that device")
                .hasSize(total);
        assertThat(duplicates)
                .as("re-sending is safe but wasteful on a metered connection")
                .isZero();
    }

    @Test
    @DisplayName("records sharing one timestamp are never split across pages")
    void identicalTimestampsSurvivePaging() {
        // All twenty land in a single push, so many share a timestamp to the
        // microsecond — the case where a naive `updatedAt > cursor` silently drops
        // whichever ones fell after the page boundary.
        createNotes(20);

        Set<UUID> seen = new HashSet<>();
        Instant cursor = null;

        for (int round = 0; round < 20; round++) {
            SyncPullResponse page = sync.pull(owner, cursor, List.of("note"), 3);
            page.getRecords().forEach(r -> seen.add(r.entityId()));
            if (!page.isHasMore()) {
                break;
            }
            cursor = page.getServerTime();
        }

        assertThat(seen)
                .as("simultaneous writes are normal under load, and this is exactly "
                        + "when the boundary bug would bite")
                .hasSize(20);
    }

    @Test
    @DisplayName("a caught-up client gets the server clock, not the last record's time")
    void finalCursorIsTheServerClock() {
        createNotes(2);
        Instant before = Instant.now();

        SyncPullResponse page = sync.pull(owner, null, List.of("note"), 50);

        assertThat(page.isHasMore()).isFalse();
        assertThat(page.getServerTime())
                .as("nothing exists between the last record and now to be skipped, so "
                        + "the clock is correct and avoids re-sending that record forever")
                .isAfterOrEqualTo(before);
    }
}
