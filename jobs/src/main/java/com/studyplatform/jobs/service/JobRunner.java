package com.studyplatform.jobs.service;

import com.studyplatform.core.exception.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Executes job work on a background thread.
 *
 * <p>{@code @Async} only takes effect on calls that arrive through the Spring proxy,
 * so this lives on its own bean rather than as a method of {@link JobService}. A
 * self-invoked {@code @Async} method runs inline on the caller's thread — which would
 * silently reinstate exactly the blocking behaviour jobs exist to avoid.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class JobRunner {

    private final JobStore jobStore;

    @Async
    public void run(UUID jobId, Supplier<JobService.JobOutcome> work) {
        jobStore.markRunning(jobId);

        try {
            JobService.JobOutcome outcome = work.get();
            jobStore.markCompleted(
                    jobId,
                    outcome != null ? outcome.resultId() : null,
                    outcome != null ? outcome.resultType() : null,
                    outcome != null ? outcome.payload() : null);

        } catch (ApiException e) {
            // Already phrased for a user.
            jobStore.markFailed(jobId, e.getMessage());

        } catch (Exception e) {
            // Anything else is an internal fault. Log the detail; show the user a
            // message that leaks no provider or stack information.
            log.error("Job {} failed", jobId, e);
            jobStore.markFailed(jobId,
                    "La génération n'a pas abouti à cause d'une erreur interne. "
                            + "Réessayez dans un instant.");
        }
    }
}
