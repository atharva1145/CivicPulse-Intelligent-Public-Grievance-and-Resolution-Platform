package com.civicpulse;

import static org.junit.jupiter.api.Assertions.*;

import com.civicpulse.dto.AuthDtos.*;
import com.civicpulse.dto.ComplaintDtos.*;
import com.civicpulse.model.*;
import com.civicpulse.repository.ComplaintRepository;
import com.civicpulse.repository.UserAccountRepository;
import com.civicpulse.service.*;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.Duration;
import java.time.Instant;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class CivicPulsePlatformTests {

    @Autowired
    private AuthService authService;

    @Autowired
    private DuplicateDetectionService duplicateService;

    @Autowired
    private ClassificationService classificationService;

    @Autowired
    private ComplaintService complaintService;

    @Autowired
    private SlaEngineService slaEngineService;

    @Autowired
    private AnalyticsService analyticsService;

    @Autowired
    private Open311Service open311Service;

    @Autowired
    private ComplaintRepository complaintRepo;

    @Autowired
    private UserAccountRepository userRepo;

    @Test
    void citizenRegistrationAndIdentityVerificationWorks() {
        AuthResponse reg = authService.registerCitizen(new RegisterRequest(
                "Kavya Nair",
                "kavya.test@citizen.in",
                "+91-98000-11122",
                "Secret@123",
                "123456789012",
                "Ward-01 Shivajinagar-Deccan"
        ));
        assertNotNull(reg.token());
        assertEquals(VerificationStatus.PENDING_OTP, reg.user().verificationStatus());
        assertNotNull(reg.simulatedOtpHint());

        AuthResponse verified = authService.verifyIdentity(new VerifyIdentityRequest(
                "kavya.test@citizen.in",
                "123456789012",
                reg.simulatedOtpHint()
        ));
        assertEquals(VerificationStatus.VERIFIED, verified.user().verificationStatus());
        assertEquals("********9012", verified.user().maskedGovId());
    }

    @Test
    void geographicDuplicateDetectionFindsNearbyPothole() {
        DuplicateCheckResponse res = duplicateService.findDuplicates(new DuplicateCheckRequest(
                "Large pothole on FC Road Fergusson College Gate",
                "Deep road crater causing skids along Fergusson College Road",
                ComplaintCategory.POTHOLE,
                18.5228,
                73.8417
        ));
        assertTrue(res.potentialDuplicateFound(), "Should detect seeded FC Road Pune pothole within 150m");
        assertFalse(res.candidates().isEmpty());
        assertTrue(res.candidates().get(0).distanceMeters() < 150.0);
    }

    @Test
    void fullComplaintLifecycleAutoAssignResolveFeedbackAndAnalytics() {
        AuthResponse citizen = authService.login(new LoginRequest("ananya.sharma@citizen.in", "Civic@123"));
        AuthResponse worker = authService.login(new LoginRequest("vikram.field@civicpulse.gov", "Civic@123"));

        ComplaintResponse created = complaintService.submitComplaint(
                new CreateComplaintRequest(
                        "Broken kerb and pothole at Senapati Bapat Road",
                        "Deep pothole near SB Road junction",
                        ComplaintCategory.POTHOLE,
                        Severity.HIGH,
                        18.5295,
                        73.8292,
                        "Senapati Bapat Road, Shivajinagar, Pune",
                        "Ward-01 Shivajinagar-Deccan",
                        null
                ),
                null,
                citizen.user().id()
        );

        assertEquals(ComplaintStatus.ASSIGNED, created.status());
        assertEquals("PWD_ROADS", created.departmentCode());
        assertNotNull(created.assignedFieldWorkerId());

        ComplaintResponse started = complaintService.startFieldWork(
                created.id(),
                new FieldStartRequest(18.5295, 73.8292, "Arrived at SB Road"),
                worker.user().id()
        );
        assertEquals(ComplaintStatus.IN_PROGRESS, started.status());

        ComplaintResponse resolved = complaintService.resolveComplaint(
                created.id(),
                new ResolveComplaintRequest("Patched with cold-mix bitumen and compacted.", 18.5295, 73.8292),
                null,
                worker.user().id()
        );
        assertEquals(ComplaintStatus.RESOLVED, resolved.status());
        assertEquals(SlaStatus.MET, resolved.slaStatus());

        ComplaintResponse closed = complaintService.submitFeedback(
                created.id(),
                new FeedbackRequest(5, "Clean repair!", false),
                citizen.user().id()
        );
        assertEquals(ComplaintStatus.CLOSED, closed.status());
        assertEquals(5, closed.citizenRating());

        var summary = analyticsService.computeDashboardSummary();
        assertTrue(summary.totalComplaints() >= 9);
        assertFalse(summary.departmentScores().isEmpty());
        assertFalse(open311Service.getServices().isEmpty());
        assertFalse(open311Service.getRequests(null, null).isEmpty());
    }

    @Test
    void slaEngineEscalatesOverdueComplaint() {
        AuthResponse citizen = authService.login(new LoginRequest("rohit.verma@citizen.in", "Civic@123"));
        ComplaintResponse created = complaintService.submitComplaint(
                new CreateComplaintRequest(
                        "Burst water valve at Karve Road",
                        "Water leaking heavily onto footpath near Karve Putala",
                        ComplaintCategory.WATER_LEAKAGE,
                        Severity.CRITICAL,
                        18.5042,
                        73.8165,
                        "Karve Road, Kothrud, Pune",
                        "Ward-04 Kothrud-Warje",
                        null
                ),
                null,
                citizen.user().id()
        );

        Complaint entity = complaintRepo.findById(created.id()).orElseThrow();
        entity.setCreatedAt(Instant.now().minus(Duration.ofHours(30)));
        entity.setSlaDeadline(Instant.now().minus(Duration.ofHours(6)));
        complaintRepo.save(entity);

        int transitions = slaEngineService.evaluateAllOpenSlas();
        assertTrue(transitions >= 1);

        Complaint updated = complaintRepo.findById(created.id()).orElseThrow();
        assertEquals(SlaStatus.BREACHED, updated.getSlaStatus());
        assertTrue(updated.getEscalationLevel() >= 2);
    }

    @Test
    void unverifiedCitizenBlockedUntilOtpVerified() {
        AuthResponse reg = authService.registerCitizen(new RegisterRequest(
                "Aarav Joshi",
                "aarav.unverified@citizen.in",
                "+91-98111-77788",
                "Secret@123",
                "987654321012",
                "Ward-05 Baner-Aundh"
        ));

        assertThrows(IllegalStateException.class, () -> complaintService.submitComplaint(
                new CreateComplaintRequest(
                        "Garbage pile on Baner Road",
                        "Waste overflowing near Balewadi Phata",
                        ComplaintCategory.GARBAGE,
                        Severity.MEDIUM,
                        18.5590,
                        73.7868,
                        "Baner Road, Pune",
                        "Ward-05 Baner-Aundh",
                        null
                ),
                null,
                reg.user().id()
        ));
    }

    @Test
    void communitySupportAutoEscalatesSeverityAndOpen311CreatesRequest() {
        AuthResponse citizen = authService.login(new LoginRequest("ananya.sharma@citizen.in", "Civic@123"));
        ComplaintResponse created = complaintService.submitComplaint(
                new CreateComplaintRequest(
                        "Streetlight dark spot near Aundh ITI",
                        "Two streetlamp poles dark near ITI junction",
                        ComplaintCategory.STREETLIGHT,
                        Severity.LOW,
                        18.5582,
                        73.8075,
                        "ITI Road, Aundh, Pune",
                        "Ward-05 Baner-Aundh",
                        null
                ),
                null,
                citizen.user().id()
        );
        assertEquals(Severity.LOW, created.severity());

        // Single user can only upvote once (deduplicated)
        ComplaintResponse firstVote = complaintService.upvoteComplaint(created.id(), citizen.user().id());
        assertEquals(2, firstVote.upvoteCount());
        assertThrows(IllegalStateException.class, () -> complaintService.upvoteComplaint(created.id(), citizen.user().id()));

        // Distinct supporters push past 8 -> auto-escalates LOW -> HIGH
        ComplaintResponse boosted = firstVote;
        for (int i = 0; i < 6; i++) {
            AuthResponse reg = authService.registerCitizen(new RegisterRequest(
                    "Supporter " + i,
                    "supporter" + i + "@pune.in",
                    "+91-98000-0000" + i,
                    "Civic@123",
                    "12345678000" + i,
                    "Ward-05 Baner-Aundh"
            ));
            authService.verifyIdentity(new VerifyIdentityRequest(
                    "supporter" + i + "@pune.in",
                    "12345678000" + i,
                    reg.simulatedOtpHint()
            ));
            boosted = complaintService.upvoteComplaint(created.id(), reg.user().id());
        }
        assertEquals(8, boosted.upvoteCount());
        assertEquals(Severity.HIGH, boosted.severity());

        var receipt = open311Service.createRequest(
                "GARBAGE",
                18.5679,
                73.9143,
                "Viman Nagar, Pune",
                "Open311 automated sanitation alert near Symbiosis Gate",
                "Open311: Overflowing bin at Viman Nagar",
                "HIGH",
                "open311-pune@civicpulse.gov",
                "Open311",
                "Pune",
                null
        );
        assertEquals(1, receipt.size());
        assertTrue(String.valueOf(receipt.get(0).get("service_request_id")).startsWith("CP-2026-"));
    }

    @Test
    void autoClassificationGeofenceSlaPausePhashAndCsvAnalyticsWork() throws Exception {
        // 1. Auto-categorization (English + Marathi/transliterated keywords)
        CategorySuggestionResponse suggestion = classificationService.suggest(
                "Paani pipeline burst near Kothrud",
                "Severe water leakage flooding main road"
        );
        assertEquals(ComplaintCategory.WATER_LEAKAGE, suggestion.suggestedCategory());
        assertEquals(Severity.CRITICAL, suggestion.suggestedSeverity());
        assertTrue(suggestion.confidence() >= 0.7);

        // 2. Perceptual image hash (dHash) produces identical hash for identical image
        BufferedImage img = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 16, 32);
        g.setColor(Color.DARK_GRAY);
        g.fillRect(16, 0, 16, 32);
        g.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        String phash = DuplicateDetectionService.computeImageHash(baos.toByteArray());
        assertNotNull(phash);
        assertEquals(0, DuplicateDetectionService.hammingDistanceHex(phash, phash));

        // 3. Field worker geofence blocks resolution >250m away
        AuthResponse citizen = authService.login(new LoginRequest("ananya.sharma@citizen.in", "Civic@123"));
        AuthResponse worker = authService.login(new LoginRequest("vikram.field@civicpulse.gov", "Civic@123"));
        UserAccount officer = userRepo.findByEmailIgnoreCase("officer.pwd@civicpulse.gov").orElseThrow();

        ComplaintResponse ticket = complaintService.submitComplaint(
                new CreateComplaintRequest(
                        "Road sinkhole near Kothrud Stand",
                        "Deep depression beside bus bay",
                        ComplaintCategory.POTHOLE,
                        Severity.MEDIUM,
                        18.5074,
                        73.8077,
                        "Kothrud Stand, Pune",
                        "Ward-04 Kothrud-Warje",
                        null
                ),
                null,
                citizen.user().id()
        );

        assertThrows(IllegalStateException.class, () -> complaintService.resolveComplaint(
                ticket.id(),
                new ResolveComplaintRequest("Attempted remote close", 18.5679, 73.9143),
                null,
                worker.user().id()
        ));

        // 4. SLA Pause & Resume
        Complaint paused = slaEngineService.pauseSla(ticket.id(), "Awaiting traffic diversion NOC", officer);
        assertTrue(paused.isSlaPaused());
        Complaint resumed = slaEngineService.resumeSla(ticket.id(), officer);
        assertFalse(resumed.isSlaPaused());

        // 5. Analytics 7-day trend & CSV export
        var summary = analyticsService.computeDashboardSummary();
        assertEquals(7, summary.dailyTrends().size());
        String csv = analyticsService.exportComplaintsCsv();
        assertTrue(csv.contains("ServiceRequestId,Title,Category"));
        assertTrue(csv.contains(ticket.serviceRequestId()));
    }
}
