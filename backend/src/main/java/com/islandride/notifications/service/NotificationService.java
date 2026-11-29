package com.islandride.notifications.service;

import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.notifications.domain.Notification;
import com.islandride.notifications.dto.NotificationDto;
import com.islandride.notifications.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> getMyNotifications(Long userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadAtIsNull(userId);
    }

    @Transactional
    public NotificationDto markAsRead(Long userId, String notificationPublicId) {
        Notification notification = notificationRepository.findByPublicId(notificationPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found: " + notificationPublicId));

        if (!notification.getUser().getId().equals(userId)) {
            throw new ResourceNotFoundException("Notification not found: " + notificationPublicId);
        }

        if (notification.getReadAt() == null) {
            notification.setReadAt(Instant.now());
            notification = notificationRepository.save(notification);
        }
        return toDto(notification);
    }

    @Transactional
    public int markAllAsRead(Long userId) {
        List<Notification> unread = notificationRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .filter(n -> n.getReadAt() == null)
                .collect(Collectors.toList());

        Instant now = Instant.now();
        unread.forEach(n -> n.setReadAt(now));
        notificationRepository.saveAll(unread);
        return unread.size();
    }

    public NotificationDto toDto(Notification n) {
        return new NotificationDto(
                n.getPublicId(),
                n.getTitle(),
                n.getBody(),
                n.getCategory(),
                n.getReferenceId(),
                n.getTargetUrl(),
                n.getReadAt() != null,
                n.getReadAt(),
                n.getCreatedAt()
        );
    }
}

