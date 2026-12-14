package com.civicpulse.controller;

import com.civicpulse.service.Open311Service;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/open311/v2")
public class Open311Controller {

    private final Open311Service open311Service;

    public Open311Controller(Open311Service open311Service) {
        this.open311Service = open311Service;
    }

    @GetMapping("/services.json")
    public List<Map<String, Object>> services() {
        return open311Service.getServices();
    }

    @GetMapping("/requests.json")
    public List<Map<String, Object>> requests(
            @RequestParam(required = false) String status,
            @RequestParam(name = "service_code", required = false) String serviceCode) {
        return open311Service.getRequests(status, serviceCode);
    }

    @GetMapping("/requests/{serviceRequestId}.json")
    public Map<String, Object> requestDetail(@PathVariable String serviceRequestId) {
        return open311Service.getRequestByServiceRequestId(serviceRequestId);
    }

    @PostMapping(value = "/requests.json", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public List<Map<String, Object>> createFormRequest(
            @RequestParam("service_code") String serviceCode,
            @RequestParam("lat") double lat,
            @RequestParam("long") double lon,
            @RequestParam(name = "address_string", required = false) String addressString,
            @RequestParam("description") String description,
            @RequestParam(name = "attribute[title]", required = false) String title,
            @RequestParam(name = "attribute[severity]", required = false) String severity,
            @RequestParam(required = false) String email,
            @RequestParam(name = "first_name", required = false) String firstName,
            @RequestParam(name = "last_name", required = false) String lastName,
            @RequestParam(required = false) String phone) {
        return open311Service.createRequest(
                serviceCode, lat, lon, addressString, description, title, severity, email, firstName, lastName, phone);
    }

    @PostMapping(value = "/requests.json", consumes = MediaType.APPLICATION_JSON_VALUE)
    public List<Map<String, Object>> createJsonRequest(@RequestBody Map<String, Object> body) {
        String serviceCode = body.get("service_code") != null ? String.valueOf(body.get("service_code")) : null;
        double lat = Double.parseDouble(String.valueOf(body.getOrDefault("lat", 18.5204)));
        double lon = Double.parseDouble(String.valueOf(body.getOrDefault("long", 73.8567)));
        String address = body.get("address_string") != null ? String.valueOf(body.get("address_string")) : null;
        String description = body.get("description") != null ? String.valueOf(body.get("description")) : null;
        String title = body.get("title") != null ? String.valueOf(body.get("title")) : null;
        String severity = body.get("severity") != null ? String.valueOf(body.get("severity")) : null;
        String email = body.get("email") != null ? String.valueOf(body.get("email")) : null;
        String firstName = body.get("first_name") != null ? String.valueOf(body.get("first_name")) : null;
        String lastName = body.get("last_name") != null ? String.valueOf(body.get("last_name")) : null;
        String phone = body.get("phone") != null ? String.valueOf(body.get("phone")) : null;
        return open311Service.createRequest(
                serviceCode, lat, lon, address, description, title, severity, email, firstName, lastName, phone);
    }
}
