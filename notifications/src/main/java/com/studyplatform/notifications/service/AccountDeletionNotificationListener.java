package com.studyplatform.notifications.service;

import com.studyplatform.core.event.AccountDeletedEvent;
import com.studyplatform.notifications.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** A deleted account's notifications go with it. */
@Component
@RequiredArgsConstructor
public class AccountDeletionNotificationListener {

    private final NotificationRepository notifications;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onAccountDeleted(AccountDeletedEvent event) {
        notifications.deleteByUserId(event.userId());
    }
}
