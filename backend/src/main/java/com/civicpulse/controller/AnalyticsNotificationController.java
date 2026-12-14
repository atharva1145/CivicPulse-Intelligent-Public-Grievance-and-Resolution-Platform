package com.civicpulse.controller;

import com.civicpulse.dto.AnalyticsDtos.DashboardSummaryDto;
import com.civicpulse.model.NotificationMessage;
import com.civicpulse.service.AnalyticsService;
import com.civicpulse.service.NotificationQueueService;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api")
public class AnalyticsNotificationController {

    private final AnalyticsService analyticsService;
    private final NotificationQueueService notificationService;

    public AnalyticsNotificationController(
            AnalyticsService analyticsService,
            NotificationQueueService notificationService) {
        this.analyticsService = analyticsService;
        this.notificationService = notificationService;
    }

    @GetMapping("/analytics/summary")
    public DashboardSummaryDto summary() {
        return analyticsService.computeDashboardSummary();
    }

    @GetMapping(value = "/analytics/export.csv", produces = "text/csv")
    public ResponseEntity<String> exportCsv() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"civicpulse-pune-report.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(analyticsService.exportComplaintsCsv());
    }

    @GetMapping("/notifications")
    public List<NotificationMessage> notifications(@RequestParam(required = false) Long userId) {
        return notificationService.listRecent(userId);
    }

    @GetMapping(value = "/events/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamEvents() {
        return notificationService.subscribe();
    }
}
