package com.civicpulse.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class GeocodingService {

    private static final Logger log = LoggerFactory.getLogger(GeocodingService.class);

    private final RestClient restClient;
    private final Map<String, Map<String, Object>> reverseCache = new ConcurrentHashMap<>();

    public GeocodingService(
            RestClient.Builder builder,
            @Value("${civicpulse.geocoding.nominatim-url:https://nominatim.openstreetmap.org}") String nominatimUrl,
            @Value("${civicpulse.geocoding.user-agent:CivicPulse-Municipal-Platform/1.0}") String userAgent) {
        this.restClient = builder
                .baseUrl(nominatimUrl)
                .defaultHeader("User-Agent", userAgent)
                .build();
    }

    public Map<String, Object> reverseGeocode(double lat, double lon) {
        String key = String.format("%.4f,%.4f", lat, lon);
        if (reverseCache.containsKey(key)) {
            return reverseCache.get(key);
        }
        try {
            Map<String, Object> body = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/reverse")
                            .queryParam("format", "jsonv2")
                            .queryParam("lat", lat)
                            .queryParam("lon", lon)
                            .build())
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            if (body != null && body.containsKey("display_name")) {
                String displayName = String.valueOf(body.get("display_name"));
                String ward = inferWardZone(lat, lon, displayName);
                Map<String, Object> result = Map.of(
                        "latitude", lat,
                        "longitude", lon,
                        "address", displayName,
                        "wardZone", ward,
                        "source", "OpenStreetMap Nominatim"
                );
                reverseCache.put(key, result);
                return result;
            }
        } catch (Exception ex) {
            log.debug("Nominatim reverse geocoding fallback for ({}, {}): {}", lat, lon, ex.getMessage());
        }

        String ward = inferWardZone(lat, lon, "");
        Map<String, Object> fallback = new LinkedHashMap<>();
        fallback.put("latitude", lat);
        fallback.put("longitude", lon);
        fallback.put("address", String.format("%s, Pune Municipal Area (%.5f, %.5f)", ward, lat, lon));
        fallback.put("wardZone", ward);
        fallback.put("source", "Pune Municipal Grid Fallback");
        return fallback;
    }

    public List<Map<String, Object>> searchAddress(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        try {
            List<Map<String, Object>> results = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/search")
                            .queryParam("format", "jsonv2")
                            .queryParam("limit", 5)
                            .queryParam("q", query)
                            .build())
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            if (results != null && !results.isEmpty()) {
                return results.stream().map(item -> {
                    double lat = Double.parseDouble(String.valueOf(item.get("lat")));
                    double lon = Double.parseDouble(String.valueOf(item.get("lon")));
                    String display = String.valueOf(item.get("display_name"));
                    Map<String, Object> mapped = new LinkedHashMap<>();
                    mapped.put("displayName", display);
                    mapped.put("latitude", lat);
                    mapped.put("longitude", lon);
                    mapped.put("wardZone", inferWardZone(lat, lon, display));
                    return mapped;
                }).toList();
            }
        } catch (Exception ex) {
            log.debug("Nominatim search fallback for '{}': {}", query, ex.getMessage());
        }
        return List.of();
    }

    public String inferWardZone(double lat, double lon, String addressHint) {
        String lower = addressHint == null ? "" : addressHint.toLowerCase();
        if (lower.contains("shivajinagar") || lower.contains("deccan") || lower.contains("fc road")
                || lower.contains("jm road") || lower.contains("camp")) {
            return "Ward-01 Shivajinagar-Deccan";
        }
        if (lower.contains("kothrud") || lower.contains("karve") || lower.contains("warje") || lower.contains("paud")) {
            return "Ward-04 Kothrud-Warje";
        }
        if (lower.contains("baner") || lower.contains("aundh") || lower.contains("balewadi") || lower.contains("hinjewadi")) {
            return "Ward-05 Baner-Aundh";
        }
        if (lower.contains("viman nagar") || lower.contains("kharadi") || lower.contains("koregaon") || lower.contains("kalyani")) {
            return "Ward-07 Viman Nagar-Kharadi";
        }
        if (lower.contains("swargate") || lower.contains("katraj") || lower.contains("bibwewadi") || lower.contains("sinhagad")) {
            return "Ward-08 Swargate-Katraj";
        }
        if (lower.contains("hadapsar") || lower.contains("magarpatta") || lower.contains("kondhwa") || lower.contains("mundhwa")) {
            return "Ward-11 Hadapsar-Mundhwa";
        }
        // Deterministic spatial grid assignment across Pune municipal zones
        if (lat >= 18.545) {
            return lon >= 73.875 ? "Ward-07 Viman Nagar-Kharadi" : "Ward-05 Baner-Aundh";
        }
        if (lat < 18.508) {
            return lon >= 73.895 ? "Ward-11 Hadapsar-Mundhwa" : "Ward-08 Swargate-Katraj";
        }
        if (lon < 73.825) {
            return "Ward-04 Kothrud-Warje";
        }
        if (lon > 73.895) {
            return "Ward-11 Hadapsar-Mundhwa";
        }
        return "Ward-01 Shivajinagar-Deccan";
    }
}
