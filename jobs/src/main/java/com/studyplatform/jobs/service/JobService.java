package com.studyplatform.jobs.service;

import com.studyplatform.jobs.dto.job.JobResponse;
import com.studyplatform.jobs.entity.Job;
import com.studyplatform.core.entity.User;
import com.studyplatform.jobs.enums.JobType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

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
public class JobService {

    private final JobStore jobStore;
    private final JobRunner jobRunner;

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
        Job job = jobStore.createPending(user, type, title);
        jobRunner.run(job.getId(), work);
        return jobStore.toResponse(job);
    }
}
