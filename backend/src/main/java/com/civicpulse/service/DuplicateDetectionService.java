package com.civicpulse.service;

import com.civicpulse.dto.ComplaintDtos.DuplicateCandidate;
import com.civicpulse.dto.ComplaintDtos.DuplicateCheckRequest;
import com.civicpulse.dto.ComplaintDtos.DuplicateCheckResponse;
import com.civicpulse.model.Complaint;
import com.civicpulse.model.ComplaintStatus;
import com.civicpulse.repository.ComplaintRepository;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.*;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class DuplicateDetectionService {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;
    private static final Set<ComplaintStatus> ACTIVE_MASTER_STATUSES = Set.of(
            ComplaintStatus.SUBMITTED,
            ComplaintStatus.ASSIGNED,
            ComplaintStatus.IN_PROGRESS,
            ComplaintStatus.REOPENED
    );

    private final ComplaintRepository complaintRepo;
    private final double maxRadiusMeters;
    private final double similarityThreshold;

    public DuplicateDetectionService(
            ComplaintRepository complaintRepo,
            @Value("${civicpulse.duplicate.radius-meters:150.0}") double maxRadiusMeters,
            @Value("${civicpulse.duplicate.similarity-threshold:0.38}") double similarityThreshold) {
        this.complaintRepo = complaintRepo;
        this.maxRadiusMeters = maxRadiusMeters;
        this.similarityThreshold = similarityThreshold;
    }

    public DuplicateCheckResponse findDuplicates(DuplicateCheckRequest req) {
        List<Complaint> activeComplaints = complaintRepo.findByStatusIn(ACTIVE_MASTER_STATUSES);
        String queryText = normalize(req.title()) + " " + normalize(req.description());

        List<DuplicateCandidate> candidates = new ArrayList<>();
        for (Complaint existing : activeComplaints) {
            double distanceMeters = haversineMeters(
                    req.latitude(), req.longitude(),
                    existing.getLatitude(), existing.getLongitude()
            );

            boolean exactPhotoMatch = req.imagePhash() != null && existing.getImagePhash() != null
                    && hammingDistanceHex(req.imagePhash(), existing.getImagePhash()) <= 6;

            if (distanceMeters > maxRadiusMeters && !exactPhotoMatch) {
                continue;
            }

            String existingText = normalize(existing.getTitle()) + " " + normalize(existing.getDescription());
            double textSimilarity = computeTextSimilarity(queryText, existingText);
            double proximityScore = Math.max(0.0, 1.0 - (distanceMeters / maxRadiusMeters));
            boolean sameCategory = req.category() != null && req.category() == existing.getCategory();
            double categoryBonus = sameCategory ? 0.25 : 0.0;

            double combinedScore = exactPhotoMatch
                    ? 0.98
                    : Math.min(1.0, (0.45 * proximityScore) + (0.35 * textSimilarity) + categoryBonus);

            boolean qualifies = exactPhotoMatch
                    || (sameCategory && (distanceMeters <= 65.0 || textSimilarity >= 0.18))
                    || combinedScore >= similarityThreshold;

            if (qualifies) {
                candidates.add(new DuplicateCandidate(
                        existing.getId(),
                        existing.getServiceRequestId(),
                        existing.getTitle(),
                        existing.getAddress(),
                        existing.getCategory(),
                        existing.getStatus(),
                        Math.round(distanceMeters * 10.0) / 10.0,
                        Math.round(textSimilarity * 100.0) / 100.0,
                        Math.round(combinedScore * 100.0) / 100.0,
                        existing.getUpvoteCount(),
                        exactPhotoMatch
                ));
            }
        }

        candidates.sort(Comparator.comparingDouble(DuplicateCandidate::combinedScore).reversed());
        return new DuplicateCheckResponse(!candidates.isEmpty(), candidates);
    }

    /**
     * Computes a 64-bit perceptual difference hash (dHash) over a 9x8 grayscale downsample.
     */
    public static String computeImageHash(byte[] imageBytes) {
        if (imageBytes == null || imageBytes.length == 0) {
            return null;
        }
        try {
            BufferedImage src = ImageIO.read(new ByteArrayInputStream(imageBytes));
            if (src == null) {
                return null;
            }
            BufferedImage scaled = new BufferedImage(9, 8, BufferedImage.TYPE_BYTE_GRAY);
            Graphics2D g = scaled.createGraphics();
            g.drawImage(src.getScaledInstance(9, 8, Image.SCALE_SMOOTH), 0, 0, null);
            g.dispose();

            long hash = 0L;
            int bit = 0;
            for (int y = 0; y < 8; y++) {
                for (int x = 0; x < 8; x++) {
                    int left = scaled.getRaster().getSample(x, y, 0);
                    int right = scaled.getRaster().getSample(x + 1, y, 0);
                    if (left > right) {
                        hash |= (1L << bit);
                    }
                    bit++;
                }
            }
            return String.format("%016x", hash);
        } catch (Exception ex) {
            return null;
        }
    }

    public static int hammingDistanceHex(String hexA, String hexB) {
        if (hexA == null || hexB == null || hexA.length() != 16 || hexB.length() != 16) {
            return 64;
        }
        long a = Long.parseUnsignedLong(hexA, 16);
        long b = Long.parseUnsignedLong(hexB, 16);
        return Long.bitCount(a ^ b);
    }

    public static double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_METERS * c;
    }

    public static double computeTextSimilarity(String a, String b) {
        if (a.isBlank() || b.isBlank()) {
            return 0.0;
        }
        double jaccard = tokenJaccard(a, b);
        double trigramCosine = trigramCosine(a, b);
        return (0.55 * jaccard) + (0.45 * trigramCosine);
    }

    private static double tokenJaccard(String a, String b) {
        Set<String> tokensA = tokenize(a);
        Set<String> tokensB = tokenize(b);
        if (tokensA.isEmpty() || tokensB.isEmpty()) {
            return 0.0;
        }
        Set<String> intersection = new HashSet<>(tokensA);
        intersection.retainAll(tokensB);
        Set<String> union = new HashSet<>(tokensA);
        union.addAll(tokensB);
        return (double) intersection.size() / union.size();
    }

    private static double trigramCosine(String a, String b) {
        Map<String, Integer> freqA = trigrams(a);
        Map<String, Integer> freqB = trigrams(b);
        if (freqA.isEmpty() || freqB.isEmpty()) {
            return 0.0;
        }
        double dot = 0.0;
        for (Map.Entry<String, Integer> e : freqA.entrySet()) {
            Integer countB = freqB.get(e.getKey());
            if (countB != null) {
                dot += e.getValue() * countB;
            }
        }
        double normA = Math.sqrt(freqA.values().stream().mapToDouble(v -> v * v).sum());
        double normB = Math.sqrt(freqB.values().stream().mapToDouble(v -> v * v).sum());
        return (normA == 0 || normB == 0) ? 0.0 : dot / (normA * normB);
    }

    private static Map<String, Integer> trigrams(String text) {
        String compact = text.replaceAll("\\s+", " ").trim();
        Map<String, Integer> counts = new HashMap<>();
        if (compact.length() < 3) {
            counts.put(compact, 1);
            return counts;
        }
        for (int i = 0; i <= compact.length() - 3; i++) {
            String tri = compact.substring(i, i + 3);
            counts.merge(tri, 1, Integer::sum);
        }
        return counts;
    }

    private static Set<String> tokenize(String text) {
        Set<String> stopWords = Set.of("the", "and", "near", "with", "for", "from", "this", "that", "there", "here");
        Set<String> tokens = new HashSet<>();
        for (String part : text.split("\\s+")) {
            if (part.length() > 2 && !stopWords.contains(part)) {
                tokens.add(part);
            }
        }
        return tokens;
    }

    private static String normalize(String input) {
        if (input == null) {
            return "";
        }
        return input.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s]", " ").trim();
    }
}
