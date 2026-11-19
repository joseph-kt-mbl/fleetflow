package com.fleetflow.notification;

import com.fleetflow.common.PageResponse;
import com.fleetflow.notification.NotificationService.NotificationView;
import com.fleetflow.security.CurrentUser;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final NotificationService service;

    public NotificationController(NotificationService service) { this.service = service; }

    /** Every user only ever sees their own notifications. */
    @GetMapping
    public PageResponse<NotificationView> mine(@RequestParam(defaultValue = "false") boolean unreadOnly,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return service.mine(CurrentUser.require(), unreadOnly, page, size);
    }

    @PostMapping("/{id}/read")
    public NotificationView read(@PathVariable UUID id) { return service.markRead(CurrentUser.require(), id); }
}
