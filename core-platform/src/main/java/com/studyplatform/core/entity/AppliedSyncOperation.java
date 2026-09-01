package com.studyplatform.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * A record that one client operation has already been applied.
 *
 * <p>This is what makes uploads safe to retry. A phone on a poor connection routinely
 * sends a batch, never sees the reply, and sends it again; without this the second
 * attempt would create a second note. The primary key is the client's own operation id,
 * so the database enforces exactly-once regardless of what the application does.
 */
@Entity
@Table(name = "sync_operations")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AppliedSyncOperation {

    /** The client-generated operation id. Deliberately not server-assigned. */
    @Id
    private UUID operationId;

    @Column(nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private String entityType;

    @Column(nullable = false)
    private UUID entityId;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant appliedAt;
}
