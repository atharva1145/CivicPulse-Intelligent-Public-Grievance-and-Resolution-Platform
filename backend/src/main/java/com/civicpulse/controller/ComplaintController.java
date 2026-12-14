package com.civicpulse.controller;

import com.civicpulse.dto.ComplaintDtos.*;
import com.civicpulse.model.ComplaintCategory;
import com.civicpulse.model.ComplaintStatus;
import com.civicpulse.model.Severity;
import com.civicpulse.security.AuthenticatedUser;
import com.civicpulse.service.ClassificationService;
import com.civicpulse.service.ComplaintService;
import com.civicpulse.service.DuplicateDetectionService;
import java.io.IOException;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/complaints")
public class ComplaintController {

    private final ComplaintService complaintService;
    private final DuplicateDetectionService duplicateService;
    private final ClassificationService classificationService;

    public ComplaintController(
            ComplaintService complaintService,
            DuplicateDetectionService duplicateService,
            ClassificationService classificationService) {
        this.complaintService = complaintService;
        this.duplicateService = duplicateService;
        this.classificationService = classificationService;
    }

    @GetMapping
    public List<ComplaintResponse> list(
            @RequestParam(required = false) ComplaintCategory category,
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) String wardZone,
            @RequestParam(required = false) Long citizenId,
            @RequestParam(required = false) Long fieldWorkerId) {
        return complaintService.listComplaints(category, status, wardZone, citizenId, fieldWorkerId);
    }

    @GetMapping("/{id}")
    public ComplaintDetailResponse detail(@PathVariable Long id) {
        return complaintService.getComplaintDetail(id);
    }

    @PostMapping("/suggest-category")
    public CategorySuggestionResponse suggestCategory(@RequestBody CategorySuggestionRequest request) {
        return classificationService.suggest(request.title(), request.description());
    }

    @PostMapping(value = "/check-duplicates", consumes = MediaType.APPLICATION_JSON_VALUE)
    public DuplicateCheckResponse checkDuplicates(@RequestBody DuplicateCheckRequest request) {
        return duplicateService.findDuplicates(request);
    }

    @PostMapping(value = "/check-duplicates", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DuplicateCheckResponse checkDuplicatesMultipart(
            @RequestParam(required = false, defaultValue = "") String title,
            @RequestParam(required = false, defaultValue = "") String description,
            @RequestParam(required = false) ComplaintCategory category,
            @RequestParam double latitude,
            @RequestParam double longitude,
            @RequestPart(required = false) MultipartFile photo) throws IOException {
        String phash = (photo != null && !photo.isEmpty())
                ? DuplicateDetectionService.computeImageHash(photo.getBytes())
                : null;
        return duplicateService.findDuplicates(
                new DuplicateCheckRequest(title, description, category, latitude, longitude, phash));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("isAuthenticated()")
    public ComplaintResponse submitJson(
            @RequestBody CreateComplaintRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return complaintService.submitComplaint(request, null, user.userId());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("isAuthenticated()")
    public ComplaintResponse submitMultipart(
            @RequestParam String title,
            @RequestParam String description,
            @RequestParam ComplaintCategory category,
            @RequestParam(required = false, defaultValue = "MEDIUM") Severity severity,
            @RequestParam double latitude,
            @RequestParam double longitude,
            @RequestParam(required = false) String address,
            @RequestParam(required = false) String wardZone,
            @RequestParam(required = false) Long linkDuplicateToId,
            @RequestPart(required = false) MultipartFile photo,
            @AuthenticationPrincipal AuthenticatedUser user) {
        CreateComplaintRequest req = new CreateComplaintRequest(
                title, description, category, severity, latitude, longitude, address, wardZone, linkDuplicateToId
        );
        return complaintService.submitComplaint(req, photo, user.userId());
    }

    @PostMapping("/{id}/upvote")
    @PreAuthorize("isAuthenticated()")
    public ComplaintResponse upvote(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return complaintService.upvoteComplaint(id, user.userId());
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('OFFICER','ADMIN')")
    public ComplaintResponse assign(
            @PathVariable Long id,
            @RequestBody AssignRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return complaintService.manualAssign(id, request, user.userId());
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("hasAnyRole('FIELD_WORKER','OFFICER','ADMIN')")
    public ComplaintResponse startWork(
            @PathVariable Long id,
            @RequestBody(required = false) FieldStartRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return complaintService.startFieldWork(id, request, user.userId());
    }

    @PostMapping(value = "/{id}/resolve", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('FIELD_WORKER','OFFICER','ADMIN')")
    public ComplaintResponse resolveJson(
            @PathVariable Long id,
            @RequestBody ResolveComplaintRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return complaintService.resolveComplaint(id, request, null, user.userId());
    }

    @PostMapping(value = "/{id}/resolve", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('FIELD_WORKER','OFFICER','ADMIN')")
    public ComplaintResponse resolveMultipart(
            @PathVariable Long id,
            @RequestParam String resolutionNotes,
            @RequestParam(required = false) Double checkInLat,
            @RequestParam(required = false) Double checkInLng,
            @RequestPart(required = false) MultipartFile evidencePhoto,
            @AuthenticationPrincipal AuthenticatedUser user) {
        ResolveComplaintRequest req = new ResolveComplaintRequest(resolutionNotes, checkInLat, checkInLng);
        return complaintService.resolveComplaint(id, req, evidencePhoto, user.userId());
    }

    @PostMapping("/{id}/feedback")
    @PreAuthorize("isAuthenticated()")
    public ComplaintResponse feedback(
            @PathVariable Long id,
            @RequestBody FeedbackRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return complaintService.submitFeedback(id, request, user.userId());
    }
}
