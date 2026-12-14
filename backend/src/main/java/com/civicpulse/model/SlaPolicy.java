package com.civicpulse.model;

import jakarta.persistence.*;

@Entity
@Table(name = "sla_policies", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"category", "severity"})
})
public class SlaPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ComplaintCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Severity severity;

    @Column(nullable = false)
    private int targetHours;

    @Column(nullable = false)
    private int warningThresholdPercent = 75;

    @Column(nullable = false, length = 80)
    private String escalationL1Role = "Department Duty Officer";

    @Column(nullable = false, length = 80)
    private String escalationL2Role = "Ward Executive Engineer";

    @Column(nullable = false, length = 80)
    private String escalationL3Role = "Municipal Commissioner";

    public SlaPolicy() {
    }

    public SlaPolicy(ComplaintCategory category, Severity severity, int targetHours, int warningThresholdPercent) {
        this.category = category;
        this.severity = severity;
        this.targetHours = targetHours;
        this.warningThresholdPercent = warningThresholdPercent;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ComplaintCategory getCategory() { return category; }
    public void setCategory(ComplaintCategory category) { this.category = category; }
    public Severity getSeverity() { return severity; }
    public void setSeverity(Severity severity) { this.severity = severity; }
    public int getTargetHours() { return targetHours; }
    public void setTargetHours(int targetHours) { this.targetHours = targetHours; }
    public int getWarningThresholdPercent() { return warningThresholdPercent; }
    public void setWarningThresholdPercent(int warningThresholdPercent) { this.warningThresholdPercent = warningThresholdPercent; }
    public String getEscalationL1Role() { return escalationL1Role; }
    public void setEscalationL1Role(String escalationL1Role) { this.escalationL1Role = escalationL1Role; }
    public String getEscalationL2Role() { return escalationL2Role; }
    public void setEscalationL2Role(String escalationL2Role) { this.escalationL2Role = escalationL2Role; }
    public String getEscalationL3Role() { return escalationL3Role; }
    public void setEscalationL3Role(String escalationL3Role) { this.escalationL3Role = escalationL3Role; }
}
