package com.civicpulse.service;

import com.civicpulse.dto.AnalyticsDtos.DailyTrendPoint;
import com.civicpulse.dto.AnalyticsDtos.DashboardSummaryDto;
import com.civicpulse.dto.AnalyticsDtos.DepartmentScoreDto;
import com.civicpulse.model.*;
import com.civicpulse.repository.ComplaintRepository;
import com.civicpulse.repository.DepartmentRepository;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class AnalyticsService {

    private final ComplaintRepository complaintRepo;
    private final DepartmentRepository departmentRepo;

    public AnalyticsService(ComplaintRepository complaintRepo, DepartmentRepository departmentRepo) {
        this.complaintRepo = complaintRepo;
        this.departmentRepo = departmentRepo;
    }

    public DashboardSummaryDto computeDashboardSummary() {
        List<Complaint> all = complaintRepo.findAll();
        List<Complaint> primaryComplaints = all.stream()
                .filter(c -> c.getStatus() != ComplaintStatus.DUPLICATE_LINKED)
                .toList();

        long duplicatesPrevented = all.stream()
                .filter(c -> c.getStatus() == ComplaintStatus.DUPLICATE_LINKED)
                .count();

        long total = primaryComplaints.size();
        long resolved = primaryComplaints.stream()
                .filter(c -> c.getStatus() == ComplaintStatus.RESOLVED || c.getStatus() == ComplaintStatus.CLOSED)
                .count();
        long open = total - resolved;
        long escalated = primaryComplaints.stream()
                .filter(c -> c.getEscalationLevel() > 0)
                .count();
        long breached = primaryComplaints.stream()
                .filter(c -> c.getSlaStatus() == SlaStatus.BREACHED)
                .count();
        long atRisk = primaryComplaints.stream()
                .filter(c -> c.getSlaStatus() == SlaStatus.AT_RISK)
                .count();

        double slaCompliance = total == 0 ? 100.0 : round2(((double) (total - breached) / total) * 100.0);

        double avgResolutionHours = round2(primaryComplaints.stream()
                .filter(c -> c.getResolvedAt() != null)
                .mapToDouble(c -> Duration.between(c.getCreatedAt(), c.getResolvedAt()).toMinutes() / 60.0)
                .average()
                .orElse(0.0));

        double avgRating = round2(primaryComplaints.stream()
                .filter(c -> c.getCitizenRating() != null)
                .mapToInt(Complaint::getCitizenRating)
                .average()
                .orElse(0.0));

        Map<String, Long> byCategory = new LinkedHashMap<>();
        for (ComplaintCategory cat : ComplaintCategory.values()) {
            long count = primaryComplaints.stream().filter(c -> c.getCategory() == cat).count();
            if (count > 0) {
                byCategory.put(cat.getDisplayName(), count);
            }
        }

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (ComplaintStatus st : ComplaintStatus.values()) {
            long count = all.stream().filter(c -> c.getStatus() == st).count();
            if (count > 0) {
                byStatus.put(st.name(), count);
            }
        }

        Map<String, Long> byWard = new LinkedHashMap<>();
        for (Complaint c : primaryComplaints) {
            String ward = c.getWardZone() != null && !c.getWardZone().isBlank() ? c.getWardZone() : "Unassigned";
            byWard.merge(ward, 1L, Long::sum);
        }

        List<DepartmentScoreDto> deptScores = computeDepartmentScores(primaryComplaints);
        List<DailyTrendPoint> dailyTrends = computeDailyTrends(primaryComplaints, 7);

        return new DashboardSummaryDto(
                total,
                open,
                resolved,
                escalated,
                breached,
                atRisk,
                duplicatesPrevented,
                slaCompliance,
                avgResolutionHours,
                avgRating,
                byCategory,
                byStatus,
                byWard,
                deptScores,
                dailyTrends
        );
    }

    public String exportComplaintsCsv() {
        List<Complaint> complaints = complaintRepo.findAllByOrderByCreatedAtDesc();
        StringBuilder sb = new StringBuilder();
        sb.append("ServiceRequestId,Title,Category,Severity,Status,Ward,Department,SlaStatus,EscalationLevel,SlaPaused,Upvotes,CreatedAt,ResolvedAt\n");
        for (Complaint c : complaints) {
            sb.append(csvCell(c.getServiceRequestId())).append(',')
                    .append(csvCell(c.getTitle())).append(',')
                    .append(csvCell(c.getCategory().name())).append(',')
                    .append(csvCell(c.getSeverity().name())).append(',')
                    .append(csvCell(c.getStatus().name())).append(',')
                    .append(csvCell(c.getWardZone())).append(',')
                    .append(csvCell(c.getDepartment() != null ? c.getDepartment().getName() : "")).append(',')
                    .append(csvCell(c.getSlaStatus().name())).append(',')
                    .append(c.getEscalationLevel()).append(',')
                    .append(c.isSlaPaused()).append(',')
                    .append(c.getUpvoteCount()).append(',')
                    .append(csvCell(c.getCreatedAt().toString())).append(',')
                    .append(csvCell(c.getResolvedAt() != null ? c.getResolvedAt().toString() : ""))
                    .append('\n');
        }
        return sb.toString();
    }

    private List<DailyTrendPoint> computeDailyTrends(List<Complaint> primaryComplaints, int days) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        List<DailyTrendPoint> points = new ArrayList<>();
        for (int i = days - 1; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            long submitted = primaryComplaints.stream()
                    .filter(c -> c.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate().equals(day))
                    .count();
            long resolved = primaryComplaints.stream()
                    .filter(c -> c.getResolvedAt() != null
                            && c.getResolvedAt().atZone(ZoneOffset.UTC).toLocalDate().equals(day))
                    .count();
            long breached = primaryComplaints.stream()
                    .filter(c -> c.getSlaStatus() == SlaStatus.BREACHED
                            && c.getSlaDeadline().atZone(ZoneOffset.UTC).toLocalDate().equals(day))
                    .count();
            points.add(new DailyTrendPoint(day.toString(), submitted, resolved, breached));
        }
        return points;
    }

    private List<DepartmentScoreDto> computeDepartmentScores(List<Complaint> primaryComplaints) {
        List<Department> departments = departmentRepo.findAll();
        List<DepartmentScoreDto> scores = new ArrayList<>();

        for (Department dept : departments) {
            List<Complaint> deptComplaints = primaryComplaints.stream()
                    .filter(c -> c.getDepartment() != null && c.getDepartment().getId().equals(dept.getId()))
                    .toList();

            long totalAssigned = deptComplaints.size();
            long resolvedCount = deptComplaints.stream()
                    .filter(c -> c.getStatus() == ComplaintStatus.RESOLVED || c.getStatus() == ComplaintStatus.CLOSED)
                    .count();
            long breachedCount = deptComplaints.stream()
                    .filter(c -> c.getSlaStatus() == SlaStatus.BREACHED)
                    .count();

            double slaCompliance = totalAssigned == 0 ? 100.0
                    : round2(((double) (totalAssigned - breachedCount) / totalAssigned) * 100.0);
            double resolutionRate = totalAssigned == 0 ? 100.0
                    : ((double) resolvedCount / totalAssigned) * 100.0;

            double avgResHours = round2(deptComplaints.stream()
                    .filter(c -> c.getResolvedAt() != null)
                    .mapToDouble(c -> Duration.between(c.getCreatedAt(), c.getResolvedAt()).toMinutes() / 60.0)
                    .average()
                    .orElse(0.0));

            double avgRating = round2(deptComplaints.stream()
                    .filter(c -> c.getCitizenRating() != null)
                    .mapToInt(Complaint::getCitizenRating)
                    .average()
                    .orElse(4.2));

            double ratingPct = (avgRating / 5.0) * 100.0;
            double compositeScore = totalAssigned == 0 ? 100.0
                    : round2((0.45 * slaCompliance) + (0.30 * resolutionRate) + (0.25 * ratingPct));

            scores.add(new DepartmentScoreDto(
                    dept.getCode(),
                    dept.getName(),
                    totalAssigned,
                    resolvedCount,
                    breachedCount,
                    slaCompliance,
                    avgResHours,
                    avgRating,
                    compositeScore
            ));
        }

        scores.sort(Comparator.comparingDouble(DepartmentScoreDto::performanceScore).reversed());
        return scores;
    }

    private String csvCell(String value) {
        if (value == null) return "\"\"";
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private double round2(double val) {
        return Math.round(val * 100.0) / 100.0;
    }
}
