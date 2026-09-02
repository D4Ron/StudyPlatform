package com.studyplatform.jobs.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyplatform.jobs.dto.job.JobResponse;
import com.studyplatform.jobs.entity.Job;
import com.studyplatform.core.entity.User;
import com.studyplatform.jobs.enums.JobStatus;
import com.studyplatform.jobs.enums.JobType;
import com.studyplatform.jobs.repository.JobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Persistence and client delivery for {@link Job}s.
 *
 * <p>Separate from {@link JobService} and {@link JobRunner} on purpose: every state
 * transition needs its own committed transaction so the client sees progress while
 * the work is still running, and Spring only applies {@code @Transactional} to calls
 * that arrive through the proxy. Keeping these methods on their own bean means the
 * runner's calls are genuinely intercepted rather than silently bypassing the proxy.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class JobStore {

    private static final int RECENT_LIMIT = 30;
    private static final Duration RETENTION = Duration.ofDays(7);

    private final JobRepository jobRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper;

    /**
     * A job that was in flight when the application stopped can never finish, so any
     * leftover is failed at startup rather than spinning forever in the user's tray.
     *
     * <p>Runs on {@code ApplicationReadyEvent} rather than {@code @PostConstruct}:
     * during construction the transactional proxy is not in place yet.
     */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void failInterruptedJobs() {
        int failed = jobRepository.failInterrupted(
                JobStatus.FAILED,
                List.of(JobStatus.PENDING, JobStatus.RUNNING),
                "This task was interrupted by a server restart. Please try again.",
                Instant.now());

        if (failed > 0) {
            log.info("Failed {} job(s) interrupted by a restart", failed);
        }
    }

    public java.util.Optional<JobResponse> findOwned(UUID jobId, UUID userId) {
        return jobRepository.findById(jobId)
                .filter(job -> job.getUser().getId().equals(userId))
                .map(this::toResponse);
    }

    public List<JobResponse> listMine(UUID userId) {
        return jobRepository.findRecent(userId, PageRequest.of(0, RECENT_LIMIT))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Job createPending(User user, JobType type, String title) {
        Job job = jobRepository.save(Job.builder()
                .user(user)
                .type(type)
                .title(title)
                .status(JobStatus.PENDING)
                .build());
        push(job);
        return job;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markRunning(UUID jobId) {
        jobRepository.findById(jobId).ifPresent(job -> {
            job.setStatus(JobStatus.RUNNING);
            push(jobRepository.save(job));
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markCompleted(UUID jobId, UUID resultId, String resultType, Object payload) {
        jobRepository.findById(jobId).ifPresent(job -> {
            job.setStatus(JobStatus.COMPLETED);
            job.setCompletedAt(Instant.now());
            job.setResultId(resultId);
            job.setResultType(resultType);
            if (payload != null) {
                job.setResultPayload(writePayload(payload));
            }
            push(jobRepository.save(job));
            log.info("Job {} ({}) completed", jobId, job.getType());
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(UUID jobId, String message) {
        jobRepository.findById(jobId).ifPresent(job -> {
            job.setStatus(JobStatus.FAILED);
            job.setErrorMessage(message);
            job.setCompletedAt(Instant.now());
            push(jobRepository.save(job));
        });
    }

    /** Finished jobs are history, not data; drop them once the tray would never show them. */
    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void purgeOldJobs() {
        int removed = jobRepository.deleteFinishedBefore(Instant.now().minus(RETENTION));
        if (removed > 0) {
            log.info("Purged {} finished jobs", removed);
        }
    }

    public JobResponse toResponse(Job job) {
        return JobResponse.builder()
                .id(job.getId())
                .type(job.getType().name())
                .status(job.getStatus().name())
                .title(job.getTitle())
                .resultId(job.getResultId())
                .resultType(job.getResultType())
                .resultPayload(readPayload(job.getResultPayload()))
                .errorMessage(job.getErrorMessage())
                .createdAt(job.getCreatedAt())
                .completedAt(job.getCompletedAt())
                .build();
    }

    private void push(Job job) {
        try {
            messagingTemplate.convertAndSend(
                    "/topic/jobs/" + job.getUser().getId(), toResponse(job));
        } catch (Exception e) {
            // The row is committed either way and the tray rebuilds from
            // /api/jobs/mine, so a broker hiccup must not fail the job.
            log.warn("Could not push job {}: {}", job.getId(), e.getMessage());
        }
    }

    private String writePayload(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            log.warn("Could not serialise job payload: {}", e.getMessage());
            return null;
        }
    }

    private JsonNode readPayload(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(raw);
        } catch (Exception e) {
            return null;
        }
    }
}
