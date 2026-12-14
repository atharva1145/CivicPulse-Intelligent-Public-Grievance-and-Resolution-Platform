package com.civicpulse.service;

import com.civicpulse.dto.ComplaintDtos.CategorySuggestionResponse;
import com.civicpulse.model.ComplaintCategory;
import com.civicpulse.model.Severity;
import java.util.*;
import org.springframework.stereotype.Service;

/**
 * Lightweight bilingual (English + Marathi/Hindi transliterated) civic grievance auto-classifier.
 */
@Service
public class ClassificationService {

    private static final Map<ComplaintCategory, List<String>> CATEGORY_KEYWORDS = Map.of(
            ComplaintCategory.POTHOLE, List.of(
                    "pothole", "crater", "road", "asphalt", "bitumen", "tar", "footpath", "kerb", "sinkhole",
                    "khadda", "rasta", "carriageway", "speedbreaker", "divider", "pavement"),
            ComplaintCategory.WATER_LEAKAGE, List.of(
                    "water", "leak", "leakage", "pipeline", "pipe", "burst", "tap", "valve", "drinking",
                    "paani", "pani", "supply", "pressure", "tanker", "jal"),
            ComplaintCategory.GARBAGE, List.of(
                    "garbage", "trash", "waste", "bin", "dustbin", "overflow", "smell", "stink", "rubbish",
                    "kachra", "swm", "litter", "uncollected", "compost", "vat"),
            ComplaintCategory.STREETLIGHT, List.of(
                    "streetlight", "light", "lamp", "led", "dark", "pole", "bulb", "flicker", "blackout",
                    "feeder", "illumination", "wire", "diva"),
            ComplaintCategory.DRAINAGE, List.of(
                    "drain", "drainage", "waterlogging", "sewer", "sewage", "manhole", "stormwater", "flood",
                    "flooding", "nalla", "gutter", "choked", "silt", "grating", "overflowing drain"),
            ComplaintCategory.TRAFFIC_SIGNAL, List.of(
                    "traffic", "signal", "junction", "crossing", "chowk", "pedestrian", "gridlock",
                    "red light", "green light", "signage", "blink", "intersection"),
            ComplaintCategory.PARK_MAINTENANCE, List.of(
                    "park", "garden", "tree", "branch", "uprooted", "lawn", "bench", "baug", "jogging",
                    "trim", "bush", "playground", "greenery"),
            ComplaintCategory.ILLEGAL_DUMPING, List.of(
                    "dumping", "debris", "rubble", "construction waste", "malba", "illegal", "encroachment",
                    "truck dump", "c&d waste")
    );

    private static final List<String> CRITICAL_TERMS = List.of(
            "burst", "blackout", "accident", "live wire", "electrocution", "hospital", "highway", "collapsed", "flooding", "emergency"
    );

    private static final List<String> HIGH_TERMS = List.of(
            "deep", "severe", "dark", "overflowing", "blocked", "gridlock", "dangerous", "skid", "3 days", "peak"
    );

    public CategorySuggestionResponse suggest(String title, String description) {
        String text = ((title != null ? title : "") + " " + (description != null ? description : ""))
                .toLowerCase(Locale.ROOT);

        ComplaintCategory bestCat = ComplaintCategory.POTHOLE;
        int bestHits = 0;
        List<String> bestMatched = List.of();

        for (Map.Entry<ComplaintCategory, List<String>> entry : CATEGORY_KEYWORDS.entrySet()) {
            List<String> matched = new ArrayList<>();
            int score = 0;
            for (String kw : entry.getValue()) {
                if (text.contains(kw)) {
                    matched.add(kw);
                    score += kw.contains(" ") ? 2 : 1;
                }
            }
            if (score > bestHits) {
                bestHits = score;
                bestCat = entry.getKey();
                bestMatched = matched;
            }
        }

        Severity severity = Severity.MEDIUM;
        for (String term : CRITICAL_TERMS) {
            if (text.contains(term)) {
                severity = Severity.CRITICAL;
                break;
            }
        }
        if (severity == Severity.MEDIUM) {
            for (String term : HIGH_TERMS) {
                if (text.contains(term)) {
                    severity = Severity.HIGH;
                    break;
                }
            }
        }

        double confidence = bestHits == 0 ? 0.35 : Math.min(0.97, 0.55 + (bestHits * 0.12));
        return new CategorySuggestionResponse(
                bestCat,
                bestCat.getDisplayName(),
                severity,
                Math.round(confidence * 100.0) / 100.0,
                String.join(", ", bestMatched)
        );
    }
}
