package pl.eduevent.notification.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import pl.eduevent.notification.api.INotificationService;
import pl.eduevent.notification.dto.MarkAllAsReadResponse;
import pl.eduevent.notification.dto.NotificationDto;
import pl.eduevent.notification.dto.UnreadCountResponse;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "Moduł 7: Powiadomienia i komunikacja z uczestnikami")
public class NotificationController {

    private final INotificationService notificationService;

    @GetMapping("/my")
    @Operation(summary = "Pobierz historię własnych powiadomień (od najnowszych)")
    public List<NotificationDto> getNotification() {
        return notificationService.getMyNotifications();
    }

    @GetMapping("/my/unread-count")
    @Operation(summary = "Pobierz liczbę nieprzeczytanych powiadomień")
    public UnreadCountResponse getUnreadCount() {
        return new UnreadCountResponse(notificationService.countMyUnread());
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Oznacz własne powiadomienie jako przeczytane")
    public NotificationDto markAsRead(@PathVariable UUID id) {
        return notificationService.markAsRead(id);
    }

    @PatchMapping("/my/read-all")
    @Operation(summary = "Oznacz wszystkie własne powiadomienia jako przeczytane")
    public MarkAllAsReadResponse markAllAsRead() {
        return new MarkAllAsReadResponse(notificationService.markAllAsRead());
    }
}
