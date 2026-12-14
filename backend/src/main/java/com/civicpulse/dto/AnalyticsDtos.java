package com.civicpulse.dto;

import java.util.List;
import java.util.Map;

public record AnalyticsDtos() {

    public record DailyTrendPoint(
            String date,
            long submittedCount,
            long resolvedCount,
            long breachedCount
    ) {}

    public record DepartmentScoreDto(
            String departmentCode,
            String departmentName,
            long totalAssigned,
            long resolvedCount,
            long breachedCount,
            double slaComplianceRate,
            double avgResolutionHours,
            double avgCitizenRating,
            double performanceScore
    ) {}

    public record DashboardSummaryDto(
            long totalComplaints,
            long openComplaints,
            long resolvedComplaints,
            long escalatedComplaints,
            long breachedSlaCount,
            long atRiskSlaCount,
            long duplicatesPrevented,
            double overallSlaComplianceRate,
            double avgResolutionHours,
            double avgCitizenRating,
            Map<String, Long> byCategory,
            Map<String, Long> byStatus,
            Map<String, Long> byWard,
            List<DepartmentScoreDto> departmentScores,
            List<DailyTrendPoint> dailyTrends
    ) {}
}
