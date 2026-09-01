package com.studyplatform.core.sync;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/** A batch of local changes drained from a client's outbox. */
@Data
public class SyncPushRequest {

    @NotEmpty(message = "A push must contain at least one operation")
    private List<SyncOperation> operations;
}
