package com.islandride.booking.api;

import com.islandride.core.security.UserPrincipal;
import com.islandride.notifications.dto.NotificationDto;
import com.islandride.notifications.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/tourist/notifications")
@PreAuthorize("hasRole('TOURIST')")
@Tag(name = "Tourist Notifications", description = "Operational notifications and rental updates for tourists")
public class TouristNotificationController {

    private final NotificationService notificationService;

    public TouristNotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @Operation(summary = "List notifications for the current tourist user")
    public ResponseEntity<List<NotificationDto>> getNotifications(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(notificationService.getMyNotifications(principal.getId()));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Get unread notifications count for the current tourist user")
    public ResponseEntity<Map<String, Long>> getUnreadCount(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(Map.of("unreadCount", notificationService.getUnreadCount(principal.getId())));
    }

    @PatchMapping("/{notificationPublicId}/read")
    @Operation(summary = "Mark a single notification as read")
    public ResponseEntity<NotificationDto> markAsRead(@AuthenticationPrincipal UserPrincipal principal,
                                                      @PathVariable String notificationPublicId) {
        return ResponseEntity.ok(notificationService.markAsRead(principal.getId(), notificationPublicId));
    }

    @PostMapping("/read-all")
    @Operation(summary = "Mark all notifications as read")
    public ResponseEntity<Map<String, Integer>> markAllAsRead(@AuthenticationPrincipal UserPrincipal principal) {
        int marked = notificationService.markAllAsRead(principal.getId());
        return ResponseEntity.ok(Map.of("markedReadCount", marked));
    }
}

