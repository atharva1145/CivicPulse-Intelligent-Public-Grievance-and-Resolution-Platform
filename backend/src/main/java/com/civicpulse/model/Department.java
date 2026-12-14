package com.civicpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "departments")
public class Department {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(nullable = false, length = 120)
    private String contactEmail;

    @Column(nullable = false)
    private int slaBaseHours;

    @Column(length = 250)
    private String serviceZones;

    @Column(length = 120)
    private String headOfficerName;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public Department() {
    }

    public Department(String code, String name, String description, String contactEmail, int slaBaseHours,
            String serviceZones, String headOfficerName) {
        this.code = code;
        this.name = name;
        this.description = description;
        this.contactEmail = contactEmail;
        this.slaBaseHours = slaBaseHours;
        this.serviceZones = serviceZones;
        this.headOfficerName = headOfficerName;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }
    public int getSlaBaseHours() { return slaBaseHours; }
    public void setSlaBaseHours(int slaBaseHours) { this.slaBaseHours = slaBaseHours; }
    public String getServiceZones() { return serviceZones; }
    public void setServiceZones(String serviceZones) { this.serviceZones = serviceZones; }
    public String getHeadOfficerName() { return headOfficerName; }
    public void setHeadOfficerName(String headOfficerName) { this.headOfficerName = headOfficerName; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
