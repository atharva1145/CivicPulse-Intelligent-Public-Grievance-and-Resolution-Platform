package com.civicpulse.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class StorageService {

    private static final Logger log = LoggerFactory.getLogger(StorageService.class);
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".webp", ".gif");
    private static final DateTimeFormatter AMZ_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");
    private static final DateTimeFormatter SHORT_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final Path uploadRoot;
    private final String provider;
    private final String s3Endpoint;
    private final String s3Bucket;
    private final String s3Region;
    private final String s3AccessKey;
    private final String s3SecretKey;
    private final String s3PublicBaseUrl;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public StorageService(
            @Value("${civicpulse.storage.upload-dir:./uploads}") String uploadDir,
            @Value("${civicpulse.storage.provider:local}") String provider,
            @Value("${civicpulse.storage.s3.endpoint:http://localhost:9000}") String s3Endpoint,
            @Value("${civicpulse.storage.s3.bucket:civicpulse-evidence}") String s3Bucket,
            @Value("${civicpulse.storage.s3.region:us-east-1}") String s3Region,
            @Value("${civicpulse.storage.s3.access-key:}") String s3AccessKey,
            @Value("${civicpulse.storage.s3.secret-key:}") String s3SecretKey,
            @Value("${civicpulse.storage.s3.public-base-url:http://localhost:9000/civicpulse-evidence}") String s3PublicBaseUrl) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.provider = provider;
        this.s3Endpoint = s3Endpoint.replaceAll("/+$", "");
        this.s3Bucket = s3Bucket;
        this.s3Region = s3Region;
        this.s3AccessKey = s3AccessKey;
        this.s3SecretKey = s3SecretKey;
        this.s3PublicBaseUrl = s3PublicBaseUrl.replaceAll("/+$", "");
        try {
            Files.createDirectories(this.uploadRoot);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not initialize upload directory: " + this.uploadRoot, ex);
        }
    }

    public String storeImage(MultipartFile file, String prefix) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        String original = file.getOriginalFilename() == null ? "image.jpg" : file.getOriginalFilename();
        int dotIdx = original.lastIndexOf('.');
        String ext = dotIdx >= 0 ? original.substring(dotIdx).toLowerCase() : ".jpg";
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("Unsupported image format. Allowed: jpg, jpeg, png, webp, gif.");
        }
        String fileName = prefix + "-" + UUID.randomUUID().toString().substring(0, 12) + ext;

        if ("s3".equalsIgnoreCase(provider)) {
            try {
                byte[] bytes = file.getBytes();
                String contentType = file.getContentType() != null ? file.getContentType() : "application/octet-stream";
                URI targetUri = URI.create(s3Endpoint + "/" + s3Bucket + "/" + fileName);
                HttpRequest.Builder builder = HttpRequest.newBuilder()
                        .uri(targetUri)
                        .header("Content-Type", contentType)
                        .timeout(Duration.ofSeconds(10))
                        .PUT(HttpRequest.BodyPublishers.ofByteArray(bytes));

                if (!s3AccessKey.isBlank() && !s3SecretKey.isBlank()) {
                    applySigV4Headers(builder, targetUri, bytes);
                }

                HttpResponse<Void> res = httpClient.send(builder.build(), HttpResponse.BodyHandlers.discarding());
                if (res.statusCode() >= 200 && res.statusCode() < 300) {
                    return s3PublicBaseUrl + "/" + fileName;
                }
                log.warn("S3 upload returned HTTP {}; falling back to local disk storage", res.statusCode());
            } catch (Exception ex) {
                log.warn("S3 upload unavailable ({}); falling back to local disk storage", ex.getMessage());
            }
        }

        Path target = uploadRoot.resolve(fileName).normalize();
        if (!target.startsWith(uploadRoot)) {
            throw new IllegalArgumentException("Invalid file path.");
        }
        try {
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return "/uploads/" + fileName;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store uploaded file.", ex);
        }
    }

    private void applySigV4Headers(HttpRequest.Builder builder, URI uri, byte[] payload) throws Exception {
        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        String amzDate = AMZ_DATE_FMT.format(now);
        String dateStamp = SHORT_DATE_FMT.format(now);
        String payloadHash = sha256Hex(payload);
        String host = uri.getPort() > 0 ? uri.getHost() + ":" + uri.getPort() : uri.getHost();

        String canonicalHeaders = "host:" + host + "\n"
                + "x-amz-content-sha256:" + payloadHash + "\n"
                + "x-amz-date:" + amzDate + "\n";
        String signedHeaders = "host;x-amz-content-sha256;x-amz-date";
        String canonicalRequest = "PUT\n" + uri.getRawPath() + "\n\n"
                + canonicalHeaders + "\n" + signedHeaders + "\n" + payloadHash;

        String scope = dateStamp + "/" + s3Region + "/s3/aws4_request";
        String stringToSign = "AWS4-HMAC-SHA256\n" + amzDate + "\n" + scope + "\n"
                + sha256Hex(canonicalRequest.getBytes(StandardCharsets.UTF_8));

        byte[] kDate = hmacSha256(("AWS4" + s3SecretKey).getBytes(StandardCharsets.UTF_8), dateStamp);
        byte[] kRegion = hmacSha256(kDate, s3Region);
        byte[] kService = hmacSha256(kRegion, "s3");
        byte[] kSigning = hmacSha256(kService, "aws4_request");
        String signature = HexFormat.of().formatHex(hmacSha256(kSigning, stringToSign));

        String authHeader = String.format(
                "AWS4-HMAC-SHA256 Credential=%s/%s, SignedHeaders=%s, Signature=%s",
                s3AccessKey, scope, signedHeaders, signature);

        builder.header("x-amz-date", amzDate)
                .header("x-amz-content-sha256", payloadHash)
                .header("Authorization", authHeader);
    }

    private String sha256Hex(byte[] data) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(data));
    }

    private byte[] hmacSha256(byte[] key, String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    }
}
