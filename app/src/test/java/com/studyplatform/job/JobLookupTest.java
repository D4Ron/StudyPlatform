package com.studyplatform.job;

import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.jobs.dto.job.JobResponse;
import com.studyplatform.jobs.entity.Job;
import com.studyplatform.jobs.enums.JobType;
import com.studyplatform.jobs.service.JobService;
import com.studyplatform.jobs.service.JobStore;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@code GET /api/jobs/{jobId}} â€” what the mobile client polls while it waits for
 * generation, since it has no WebSocket to follow the job on.
 */
class JobLookupTest extends AbstractIntegrationTest {

    @Autowired private JobService jobService;
    @Autowired private JobStore jobStore;
    @Autowired private UserRepository userRepository;

    private User owner;
    private User stranger;

    @BeforeEach
    void setUp() {
        owner = save("owner");
        stranger = save("stranger");
    }

    private User save(String prefix) {
        return userRepository.save(User.builder()
                .email(prefix + "-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Test").lastName(prefix)
                .accountType(AccountType.STUDENT).emailVerified(true).build());
    }

    @Test
    @DisplayName("the owner can poll their own job")
    void ownerCanFetch() {
        Job job = jobStore.createPending(owner, JobType.GUIDE_GENERATION, "Guide : Algebra");

        JobResponse found = jobService.getOwned(job.getId(), owner.getId());

        assertThat(found.getId()).isEqualTo(job.getId());
        assertThat(found.getStatus()).isEqualTo("PENDING");
        assertThat(found.getTitle()).isEqualTo("Guide : Algebra");
    }

    @Test
    @DisplayName("someone else's job reports not-found, not forbidden")
    void strangerIsToldNothing() {
        Job job = jobStore.createPending(owner, JobType.GUIDE_GENERATION, "Guide : Algebra");

        // Not-found rather than forbidden: whether a given job id exists is not
        // something a stranger needs confirmed, and 403 would confirm it.
        assertThatThrownBy(() -> jobService.getOwned(job.getId(), stranger.getId()))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("not found");
    }

    @Test
    @DisplayName("an unknown job id reports not-found")
    void unknownIdIsNotFound() {
        assertThatThrownBy(() -> jobService.getOwned(UUID.randomUUID(), owner.getId()))
                .isInstanceOf(ApiException.class);
    }
}
