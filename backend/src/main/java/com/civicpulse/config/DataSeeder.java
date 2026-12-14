package com.civicpulse.config;

import com.civicpulse.model.*;
import com.civicpulse.repository.*;
import com.civicpulse.service.NotificationQueueService;
import com.civicpulse.service.SlaEngineService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DataSeeder implements CommandLineRunner {

    private final DepartmentRepository departmentRepo;
    private final UserAccountRepository userRepo;
    private final SlaPolicyRepository policyRepo;
    private final ComplaintRepository complaintRepo;
    private final ComplaintTimelineEventRepository timelineRepo;
    private final PasswordEncoder passwordEncoder;
    private final SlaEngineService slaEngineService;
    private final NotificationQueueService notificationService;

    public DataSeeder(
            DepartmentRepository departmentRepo,
            UserAccountRepository userRepo,
            SlaPolicyRepository policyRepo,
            ComplaintRepository complaintRepo,
            ComplaintTimelineEventRepository timelineRepo,
            PasswordEncoder passwordEncoder,
            SlaEngineService slaEngineService,
            NotificationQueueService notificationService) {
        this.departmentRepo = departmentRepo;
        this.userRepo = userRepo;
        this.policyRepo = policyRepo;
        this.complaintRepo = complaintRepo;
        this.timelineRepo = timelineRepo;
        this.passwordEncoder = passwordEncoder;
        this.slaEngineService = slaEngineService;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (departmentRepo.count() > 0) {
            return;
        }

        Department pwd = departmentRepo.save(new Department(
                "PWD_ROADS", "PMC Road & Path Maintenance",
                "Road resurfacing, potholes, footpaths, and carriageway repair across Pune wards.",
                "pmc-roads@civicpulse.gov", 48, "Ward-01 Shivajinagar-Deccan,Ward-04 Kothrud-Warje,Ward-08 Swargate-Katraj", "Er. Rajesh Kulkarni"));
        Department water = departmentRepo.save(new Department(
                "WATER_BOARD", "PMC Water Supply & Pumping Dept",
                "Water pipeline bursts, supply leaks, and valve maintenance across Pune.",
                "pmc-water@civicpulse.gov", 24, "Ward-01 Shivajinagar-Deccan,Ward-04 Kothrud-Warje,Ward-11 Hadapsar-Mundhwa", "Er. Sunita Deshmukh"));
        Department sanitation = departmentRepo.save(new Department(
                "SANITATION", "PMC Solid Waste Management",
                "Garbage collection, container overflow, and illegal debris removal.",
                "pmc-swm@civicpulse.gov", 18, "Ward-01 Shivajinagar-Deccan,Ward-07 Viman Nagar-Kharadi,Ward-11 Hadapsar-Mundhwa", "Dr. Arvind Joshi"));
        Department lighting = departmentRepo.save(new Department(
                "STREET_LIGHTING", "PMC Electrical & Street Lighting",
                "Streetlight poles, LED fixture faults, and dark-spot illumination.",
                "pmc-lighting@civicpulse.gov", 36, "Ward-01 Shivajinagar-Deccan,Ward-05 Baner-Aundh,Ward-08 Swargate-Katraj", "Er. PriyaPatil"));
        Department drainage = departmentRepo.save(new Department(
                "SEWERAGE_DRAINAGE", "PMC Stormwater & Drainage Cell",
                "Monsoon waterlogging clearance, nalla desilting, and chamber covers.",
                "pmc-drainage@civicpulse.gov", 24, "Ward-04 Kothrud-Warje,Ward-08 Swargate-Katraj,Ward-11 Hadapsar-Mundhwa", "Er. Mohan Gokhale"));
        Department traffic = departmentRepo.save(new Department(
                "TRAFFIC_ENG", "Pune Traffic & Mobility Engineering",
                "Intersection traffic signals, pedestrian crossings, and signage.",
                "pmc-traffic@civicpulse.gov", 12, "Ward-01 Shivajinagar-Deccan,Ward-08 Swargate-Katraj", "Insp. Kavita Rao"));
        Department parks = departmentRepo.save(new Department(
                "PARKS_HORTICULTURE", "PMC Garden & Tree Authority",
                "Public garden upkeep, fallen branches, and urban green belt maintenance.",
                "pmc-gardens@civicpulse.gov", 72, "Ward-01 Shivajinagar-Deccan,Ward-08 Swargate-Katraj", "Neha Bhosale"));

        for (ComplaintCategory cat : ComplaintCategory.values()) {
            for (Severity sev : Severity.values()) {
                int targetHours = Math.max(4, (int) Math.round(cat.getDefaultSlaHours() * sev.getSlaMultiplier()));
                policyRepo.save(new SlaPolicy(cat, sev, targetHours, 75));
            }
        }

        String encodedPwd = passwordEncoder.encode("Civic@123");

        UserAccount citizen1 = createUser("Ananya Sharma", "ananya.sharma@citizen.in", "+91-98220-44210",
                encodedPwd, Role.CITIZEN, "884412349012", VerificationStatus.VERIFIED, "Ward-01 Shivajinagar-Deccan", null, 0);
        UserAccount citizen2 = createUser("Rohit Kulkarni", "rohit.verma@citizen.in", "+91-98711-23019",
                encodedPwd, Role.CITIZEN, "771290884321", VerificationStatus.VERIFIED, "Ward-04 Kothrud-Warje", null, 0);

        UserAccount officerPwd = createUser("Er. Rajesh Kulkarni", "officer.pwd@civicpulse.gov", "+91-98200-10001",
                encodedPwd, Role.OFFICER, "PMC-PWD-101", VerificationStatus.VERIFIED, "Ward-01 Shivajinagar-Deccan", pwd, 2);
        UserAccount officerWater = createUser("Er. Sunita Deshmukh", "officer.water@civicpulse.gov", "+91-98200-10002",
                encodedPwd, Role.OFFICER, "PMC-WAT-102", VerificationStatus.VERIFIED, "Ward-04 Kothrud-Warje", water, 1);
        UserAccount officerTraffic = createUser("Insp. Kavita Rao", "officer.traffic@civicpulse.gov", "+91-98200-10003",
                encodedPwd, Role.OFFICER, "PMC-TRF-103", VerificationStatus.VERIFIED, "Ward-08 Swargate-Katraj", traffic, 1);

        UserAccount workerPwd = createUser("Vikram Shinde", "vikram.field@civicpulse.gov", "+91-99200-20001",
                encodedPwd, Role.FIELD_WORKER, "FW-PMC-201", VerificationStatus.VERIFIED, "Ward-01 Shivajinagar-Deccan", pwd, 2);
        UserAccount workerWater = createUser("Meera Pawar", "meera.water@civicpulse.gov", "+91-99200-20002",
                encodedPwd, Role.FIELD_WORKER, "FW-PMC-202", VerificationStatus.VERIFIED, "Ward-04 Kothrud-Warje", water, 1);
        UserAccount workerSanitation = createUser("Suresh Jadhav", "suresh.sanitation@civicpulse.gov", "+91-99200-20003",
                encodedPwd, Role.FIELD_WORKER, "FW-PMC-203", VerificationStatus.VERIFIED, "Ward-07 Viman Nagar-Kharadi", sanitation, 1);
        UserAccount workerLighting = createUser("Deepak More", "deepak.lights@civicpulse.gov", "+91-99200-20004",
                encodedPwd, Role.FIELD_WORKER, "FW-PMC-204", VerificationStatus.VERIFIED, "Ward-05 Baner-Aundh", lighting, 1);

        UserAccount admin = createUser("PMC Commissioner Arjun Malhotra", "commissioner@civicpulse.gov", "+91-98200-99999",
                encodedPwd, Role.ADMIN, "IAS-MH-001", VerificationStatus.VERIFIED, "Ward-01 Shivajinagar-Deccan", null, 0);

        Instant now = Instant.now();

        // 1. Active Pothole on FC Road near Fergusson College Gate, Pune (great for duplicate check!)
        Complaint c1 = createComplaint(
                "CP-2026-PUN001",
                "Deep pothole on FC Road near Fergusson College Gate",
                "Large crater-like pothole (~1.4m wide) causing severe two-wheeler skids and peak-hour bottleneck along Fergusson College Road.",
                ComplaintCategory.POTHOLE, Severity.HIGH, ComplaintStatus.ASSIGNED,
                18.5226, 73.8415, "Fergusson College Road, Shivajinagar, Pune", "Ward-01 Shivajinagar-Deccan",
                citizen1, pwd, officerPwd, workerPwd, null, 6, 1,
                now.minus(Duration.ofHours(6)), now.plus(Duration.ofHours(30)), SlaStatus.ON_TRACK, 0
        );
        addTimeline(c1, "CREATED", citizen1.getFullName(), "CITIZEN", "Submitted grievance CP-2026-PUN001");
        addTimeline(c1, "AUTO_ASSIGNED", "CivicPulse Assignment Engine", "SYSTEM", "Auto-routed to PMC Road & Path Maintenance (Worker: Vikram Shinde)");

        // 2. Duplicate linked into CP-2026-PUN001
        Complaint c8 = createComplaint(
                "CP-2026-PUN008",
                "Broken asphalt depression outside FC Road Goodluck Chowk",
                "Road surface collapsed near FC Road pedestrian crossing, hazardous for commuters.",
                ComplaintCategory.POTHOLE, Severity.HIGH, ComplaintStatus.DUPLICATE_LINKED,
                18.5230, 73.8419, "Goodluck Chowk, FC Road, Deccan Gymkhana, Pune", "Ward-01 Shivajinagar-Deccan",
                citizen2, pwd, null, null, c1, 1, 0,
                now.minus(Duration.ofHours(3)), c1.getSlaDeadline(), SlaStatus.ON_TRACK, 0
        );
        addTimeline(c8, "DUPLICATE_LINKED", citizen2.getFullName(), "CITIZEN", "Merged into active master ticket CP-2026-PUN001 (61m away)");

        // 3. Breached & Escalated Water Leakage (L2) on Paud Road, Kothrud
        Complaint c2 = createComplaint(
                "CP-2026-PUN002",
                "Main drinking water pipeline burst near Vanaz Metro, Paud Road",
                "Continuous pressurized water gushing onto Paud Road carriageway causing flooding and low pressure in Kothrud.",
                ComplaintCategory.WATER_LEAKAGE, Severity.CRITICAL, ComplaintStatus.IN_PROGRESS,
                18.5074, 73.8077, "Paud Road, Near Vanaz Metro Station, Kothrud, Pune", "Ward-04 Kothrud-Warje",
                citizen2, water, officerWater, workerWater, null, 8, 0,
                now.minus(Duration.ofHours(18)), now.minus(Duration.ofHours(6)), SlaStatus.BREACHED, 2
        );
        c2.setStartedAt(now.minus(Duration.ofHours(10)));
        c2.setEscalatedAt(now.minus(Duration.ofHours(2)));
        complaintRepo.save(c2);
        addTimeline(c2, "CREATED", citizen2.getFullName(), "CITIZEN", "Submitted critical water leakage report");
        addTimeline(c2, "SLA_ESCALATED", "CivicPulse SLA Engine", "SYSTEM", "SLA breached -> Escalated to L2 Ward Executive Engineer");

        // 4. At-Risk Garbage Accumulation in Viman Nagar
        Complaint c3 = createComplaint(
                "CP-2026-PUN003",
                "Overflowing municipal garbage bin near Datta Mandir Chowk, Viman Nagar",
                "Waste uncollected for 3 days near commercial lane entrance, foul odor and stray hazard.",
                ComplaintCategory.GARBAGE, Severity.MEDIUM, ComplaintStatus.ASSIGNED,
                18.5679, 73.9143, "Datta Mandir Chowk, Viman Nagar, Pune", "Ward-07 Viman Nagar-Kharadi",
                citizen1, sanitation, officerPwd, workerSanitation, null, 4, 0,
                now.minus(Duration.ofHours(15)), now.plus(Duration.ofHours(3)), SlaStatus.AT_RISK, 0
        );
        addTimeline(c3, "SLA_WARNING", "CivicPulse SLA Engine", "SYSTEM", "75% of SLA resolution window elapsed (AT_RISK)");

        // 5. In-Progress Streetlight Outage on Baner High Street
        Complaint c4 = createComplaint(
                "CP-2026-PUN004",
                "Ten consecutive LED streetlights out on Baner High Street",
                "Entire 450m stretch between Pancard Club Road and Baner Phata completely dark after 6:30 PM.",
                ComplaintCategory.STREETLIGHT, Severity.HIGH, ComplaintStatus.IN_PROGRESS,
                18.5590, 73.7868, "Baner High Street, Baner, Pune", "Ward-05 Baner-Aundh",
                citizen2, lighting, officerPwd, workerLighting, null, 5, 0,
                now.minus(Duration.ofHours(10)), now.plus(Duration.ofHours(17)), SlaStatus.ON_TRACK, 0
        );
        c4.setStartedAt(now.minus(Duration.ofHours(2)));
        complaintRepo.save(c4);
        addTimeline(c4, "FIELD_STARTED", workerLighting.getFullName(), "FIELD_WORKER", "Checked feeder pillar near Baner Phata; replacing faulty relay and LED drivers.");

        // 6. Critical Traffic Signal Fault (Breached L3) at Swargate Chowk
        Complaint c5 = createComplaint(
                "CP-2026-PUN005",
                "Four-way traffic signal blackout at Swargate Junction",
                "All signal aspects blank at Swargate PMT bus hub junction causing severe evening gridlock.",
                ComplaintCategory.TRAFFIC_SIGNAL, Severity.CRITICAL, ComplaintStatus.ASSIGNED,
                18.5018, 73.8636, "Swargate Chowk, Jedhe Road, Pune", "Ward-08 Swargate-Katraj",
                citizen1, traffic, officerTraffic, workerLighting, null, 12, 0,
                now.minus(Duration.ofHours(20)), now.minus(Duration.ofHours(14)), SlaStatus.BREACHED, 3
        );
        c5.setEscalatedAt(now.minus(Duration.ofHours(1)));
        complaintRepo.save(c5);
        addTimeline(c5, "SLA_ESCALATED", "CivicPulse SLA Engine", "SYSTEM", "Critical SLA overdue by 14h -> Escalated to L3 PMC Municipal Commissioner");

        // 7. Resolved & Closed Pothole on JM Road with Rating
        Complaint c6 = createComplaint(
                "CP-2026-PUN006",
                "Asphalt sinkhole patched on JM Road near Balgandharva Rangmandir",
                "Road depression beside bus bay patched with hot-mix bitumen.",
                ComplaintCategory.POTHOLE, Severity.MEDIUM, ComplaintStatus.CLOSED,
                18.5214, 73.8481, "Jangli Maharaj Road, Shivajinagar, Pune", "Ward-01 Shivajinagar-Deccan",
                citizen1, pwd, officerPwd, workerPwd, null, 7, 0,
                now.minus(Duration.ofHours(40)), now.minus(Duration.ofHours(4)), SlaStatus.MET, 0
        );
        c6.setStartedAt(now.minus(Duration.ofHours(34)));
        c6.setResolvedAt(now.minus(Duration.ofHours(22)));
        c6.setResolutionNotes("Excavated loose aggregate, compacted sub-base, and laid 50mm hot-mix asphalt layer overnight.");
        c6.setCitizenRating(5);
        c6.setCitizenFeedback("Fast overnight repair on JM Road! Traffic flows smoothly now.");
        complaintRepo.save(c6);
        addTimeline(c6, "RESOLVED", workerPwd.getFullName(), "FIELD_WORKER", "Completed hot-mix asphalt patching within SLA.");
        addTimeline(c6, "FEEDBACK_SUBMITTED", citizen1.getFullName(), "CITIZEN", "Rated 5/5: Fast overnight repair on JM Road!");

        // 8. Resolved Drainage Waterlogging near Magarpatta Main Gate, Hadapsar
        Complaint c7 = createComplaint(
                "CP-2026-PUN007",
                "Blocked stormwater drain causing waterlogging near Magarpatta Main Gate",
                "Silted catch-pit blocked outflow along Pune-Solapur Highway service lane in Hadapsar.",
                ComplaintCategory.DRAINAGE, Severity.HIGH, ComplaintStatus.RESOLVED,
                18.5158, 73.9272, "Magarpatta City Main Road, Hadapsar, Pune", "Ward-11 Hadapsar-Mundhwa",
                citizen2, drainage, officerWater, workerSanitation, null, 5, 0,
                now.minus(Duration.ofHours(16)), now.plus(Duration.ofHours(2)), SlaStatus.MET, 0
        );
        c7.setStartedAt(now.minus(Duration.ofHours(12)));
        c7.setResolvedAt(now.minus(Duration.ofHours(4)));
        c7.setResolutionNotes("Desilted 45m stormwater line using jetting machine and replaced broken chamber grating.");
        c7.setCitizenRating(4);
        c7.setCitizenFeedback("Water drained within hours of PMC crew arrival.");
        complaintRepo.save(c7);

        // 9. Park Maintenance at Saras Baug
        Complaint c9 = createComplaint(
                "CP-2026-PUN009",
                "Fallen neem branch blocking jogging track at Saras Baug",
                "Large branch resting across outer walking loop after evening rain squall.",
                ComplaintCategory.PARK_MAINTENANCE, Severity.LOW, ComplaintStatus.ASSIGNED,
                18.5008, 73.8528, "Saras Baug Road, Parvati, Pune", "Ward-08 Swargate-Katraj",
                citizen2, parks, officerPwd, workerSanitation, null, 3, 0,
                now.minus(Duration.ofHours(5)), now.plus(Duration.ofHours(85)), SlaStatus.ON_TRACK, 0
        );
        addTimeline(c9, "AUTO_ASSIGNED", "CivicPulse Assignment Engine", "SYSTEM", "Assigned to PMC Garden & Tree Authority");

        // Initial Queue Notification logs for live feed
        notificationService.publishEventSync(
                officerTraffic.getId(), officerTraffic.getEmail(), "EMAIL_SIM",
                "SLA_ESCALATED_L3", "civicpulse.sla.escalated",
                "L3 Escalation: CP-2026-PUN005",
                "Swargate Junction traffic signal blackout exceeded 12h SLA breach threshold.",
                c5.getId()
        );
        notificationService.publishEventSync(
                workerPwd.getId(), workerPwd.getEmail(), "SMS_SIM",
                "FIELD_TASK_DISPATCHED", "civicpulse.field.dispatched",
                "Field Dispatch: CP-2026-PUN001",
                "Deep pothole on FC Road near Fergusson College Gate assigned to Vikram Shinde.",
                c1.getId()
        );
        notificationService.publishEventSync(
                citizen1.getId(), citizen1.getEmail(), "EMAIL_SIM",
                "COMPLAINT_RESOLVED", "civicpulse.complaints.resolved",
                "Issue Resolved: CP-2026-PUN006",
                "JM Road near Balgandharva pothole repaired within SLA. Citizen rated 5/5.",
                c6.getId()
        );

        slaEngineService.evaluateAllOpenSlas();
        List.of(admin);
    }

    private UserAccount createUser(String fullName, String email, String phone, String passwordHash,
            Role role, String govId, VerificationStatus status, String wardZone, Department dept, int activeTasks) {
        UserAccount u = new UserAccount();
        u.setFullName(fullName);
        u.setEmail(email);
        u.setPhone(phone);
        u.setPasswordHash(passwordHash);
        u.setRole(role);
        u.setGovernmentIdNumber(govId);
        u.setVerificationStatus(status);
        u.setWardZone(wardZone);
        u.setDepartment(dept);
        u.setActiveTaskCount(activeTasks);
        return userRepo.save(u);
    }

    private Complaint createComplaint(String reqId, String title, String desc, ComplaintCategory category,
            Severity severity, ComplaintStatus status, double lat, double lon, String address, String ward,
            UserAccount citizen, Department dept, UserAccount officer, UserAccount worker, Complaint master,
            int upvotes, int duplicates, Instant createdAt, Instant slaDeadline, SlaStatus slaStatus, int escalation) {
        Complaint c = new Complaint();
        c.setServiceRequestId(reqId);
        c.setTitle(title);
        c.setDescription(desc);
        c.setCategory(category);
        c.setSeverity(severity);
        c.setStatus(status);
        c.setLatitude(lat);
        c.setLongitude(lon);
        c.setAddress(address);
        c.setWardZone(ward);
        c.setCitizen(citizen);
        c.setDepartment(dept);
        c.setAssignedOfficer(officer);
        c.setAssignedFieldWorker(worker);
        c.setMasterComplaint(master);
        c.setUpvoteCount(upvotes);
        c.setDuplicateCount(duplicates);
        c.setCreatedAt(createdAt);
        c.setUpdatedAt(createdAt);
        c.setAssignedAt(createdAt.plus(Duration.ofMinutes(2)));
        c.setSlaDeadline(slaDeadline);
        c.setSlaStatus(slaStatus);
        c.setEscalationLevel(escalation);
        return complaintRepo.save(c);
    }

    private void addTimeline(Complaint c, String eventType, String actorName, String actorRole, String msg) {
        timelineRepo.save(new ComplaintTimelineEvent(c, eventType, actorName, actorRole, msg));
    }
}
