package com.studyplatform.notifications.controller;

import com.studyplatform.notifications.dto.notification.NotificationResponse;
import com.studyplatform.core.security.CurrentUser;
import com.studyplatform.core.security.UserPrincipal;
import com.studyplatform.notifications.service.NotificationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Backs the notification bell. Live delivery happens over
 * {@code /topic/notifications/{userId}}; these endpoints rebuild the list after a
 * reload and persist read state.
 */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "In-app notifications")
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping("/mine")
    public ResponseEntity<List<NotificationResponse>> listMine(
            @CurrentUser UserPrincipal principal) {
        return ResponseEntity.ok(notificationService.listMine(principal.getId()));
    }

    @PostMapping("/{notificationId}/read")
    public ResponseEntity<Void> markRead(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID notificationId) {
        notificationService.markRead(notificationId, principal.getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/read-all")
    public ResponseEntity<Void> markAllRead(@CurrentUser UserPrincipal principal) {
        notificationService.markAllRead(principal.getId());
        return ResponseEntity.noContent().build();
    }
}
