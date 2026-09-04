package com.studyplatform.jobs.service;

import com.studyplatform.jobs.dto.job.JobResponse;
import com.studyplatform.jobs.entity.Job;
import com.studyplatform.core.entity.User;
import com.studyplatform.jobs.enums.JobType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import com.studyplatform.core.exception.ApiException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Public entry point for long-running background work.
 *
 * <p>AI generation takes tens of seconds — too long to hold an HTTP request open over
 * the kind of connection this platform targets. Callers submit work here, get a
 * PENDING job back immediately, and the result arrives over
 * {@code /topic/jobs/{userId}} when it is ready.
 *
 * <pre>{@code
 * return jobService.submit(user, JobType.GUIDE_GENERATION, "Guide : " + topic,
 *         () -> {
 *             GuideResponse guide = guideService.generate(user, request);
 *             return JobOutcome.of(guide.getId(), "guide");
 *         });
 * }</pre>
 */
@Service
@RequiredArgsConstructor
@lombok.extern.slf4j.Slf4j
public class JobService {

    private final JobStore jobStore;
    private final JobRunner jobRunner;
    private final com.studyplatform.jobs.repository.JobRepository jobRepository;

    /**
     * How many AI generations one person may start per day.
     *
     * <p>Every one of these costs real money at the provider, and nothing else in the
     * system stops a single account - or a script holding one account's token - from
     * running the bill to zero in an afternoon. On a platform funded for students in
     * Togo, that is not an abstract risk: it is the difference between a bad day and
     * the AI going dark for everybody.
     *
     * <p>Generous on purpose. It is a spend guard, not a rationing scheme: a real
     * student working hard should never reach it.
     */
    @org.springframework.beans.factory.annotation.Value("${app.ai.daily-generation-limit:60}")
    private int dailyLimit;

    /**
     * What a job produced. {@code resultId} and {@code resultType} tell the client
     * where to navigate; {@code payload} carries an inline result for work that
     * produces nothing addressable, such as recommendations.
     */
    public record JobOutcome(UUID resultId, String resultType, Object payload) {

        public static JobOutcome of(UUID resultId, String resultType) {
            return new JobOutcome(resultId, resultType, null);
        }

        public static JobOutcome payloadOnly(Object payload) {
            return new JobOutcome(null, null, payload);
        }

        public static JobOutcome none() {
            return new JobOutcome(null, null, null);
        }
    }

    public List<JobResponse> listMine(UUID userId) {
        return jobStore.listMine(userId);
    }

    /**
     * Refuses a generation once the day's allowance is gone.
     *
     * <p>A rolling 24 hours rather than a calendar day: a midnight reset invites
     * somebody to spend the whole allowance twice across the boundary, and a student in
     * one timezone should not get a smaller window than one in another.
     *
     * <p>Set {@code app.ai.daily-generation-limit} to 0 to disable, which is the right
     * setting for a local build and the wrong one for anything with a billing account
     * attached.
     */
    private void enforceDailyLimit(User user) {
        if (dailyLimit <= 0) {
            return;
        }

        long used = jobRepository.countSince(
                user.getId(), Instant.now().minus(Duration.ofHours(24)));

        if (used >= dailyLimit) {
            log.warn("Generation limit reached for {} ({} in 24h)", user.getEmail(), used);
            throw ApiException.tooManyRequests(
                    "You've reached today's limit for AI generation. "
                            + "Your guides, quizzes and notes are all still here, and "
                            + "you can generate more tomorrow.");
        }
    }

    /**
     * One job, for a client that polls rather than holding a socket open.
     *
     * <p>Reports not-found rather than forbidden for someone else's job: whether a job
     * id exists is not something a stranger needs confirmed.
     */
    public JobResponse getOwned(UUID jobId, UUID userId) {
        return jobStore.findOwned(jobId, userId)
                .orElseThrow(() -> com.studyplatform.core.exception.ApiException
                        .notFound("Job not found"));
    }

    /**
     * Records the job, starts the work in the background, and returns immediately.
     *
     * <p>The job row is committed before the work begins, so a status push can never
     * reference a job the client is unable to look up.
     */
    public JobResponse submit(User user, JobType type, String title,
                              Supplier<JobOutcome> work) {
        enforceDailyLimit(user);

        Job job = jobStore.createPending(user, type, title);
        jobRunner.run(job.getId(), work);
        return jobStore.toResponse(job);
    }
}
