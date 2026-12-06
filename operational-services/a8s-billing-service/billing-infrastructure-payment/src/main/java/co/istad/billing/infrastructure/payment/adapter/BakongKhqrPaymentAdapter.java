package co.istad.billing.infrastructure.payment.adapter;

import co.istad.billing.infrastructure.payment.config.BakongProperties;
import co.istad.billing.service.port.output.BakongKhqrPort;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Infrastructure adapter calling the external Bakong KHQR Payment Gateway
 * (e.g. https://payment.anajak-khmer.site) to generate KHQR payloads and poll md5 payment status.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BakongKhqrPaymentAdapter implements BakongKhqrPort {

    private final BakongProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final Map<String, Instant> mockPayments = new ConcurrentHashMap<>();

    @Override
    public KhqrGenerationResult generateKhqr(BigDecimal amount, String currency, String billNumber, String description) {
        if (properties.isMockMode()) {
            String mockQr = buildBakongKhqrString(properties.getAccountId(), "A8S Platform", "Phnom Penh", amount, currency, billNumber);
            String md5 = md5Hex(mockQr);
            mockPayments.put(md5, Instant.now());
            log.info("[MOCK MODE] Generated simulated Bakong KHQR for bill={} amount={} {} md5={} (auto-PAID in 4s)",
                    billNumber, amount, currency, md5);
            return new KhqrGenerationResult(mockQr, md5, amount, currency);
        }

        // Official NBC Bakong Open API mode (https://api-bakong.nbc.gov.kh):
        // KHQR is generated locally in standard EMVCo TLV + CRC16-CCITT format,
        // and payment status is verified via POST /v1/check_transaction_by_md5.
        if (isOfficialNbcGateway()) {
            String qrString = buildBakongKhqrString(properties.getAccountId(), "A8S Platform", "Phnom Penh", amount, currency, billNumber);
            String md5 = md5Hex(qrString);
            log.info("[NBC BAKONG] Generated KHQR for account={} bill={} amount={} {} md5={}",
                    properties.getAccountId(), billNumber, amount, currency, md5);
            return new KhqrGenerationResult(qrString, md5, amount, currency);
        }

        String baseUrl = properties.getGatewayUrl().replaceAll("/+$", "");
        String endpoint = baseUrl + "/api/v1/khqr/generate";

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("bakongAccountId", properties.getAccountId());
        body.put("accountId", properties.getAccountId());
        body.put("amount", amount);
        body.put("currency", currency);
        body.put("billNumber", billNumber);
        body.put("description", description);

        try {
            String json = objectMapper.writeValueAsString(body);
            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));

            applySecretHeaders(reqBuilder);

            HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Bakong gateway returned HTTP " + response.statusCode() + ": " + response.body());
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode data = root.has("data") && root.get("data").isObject() ? root.get("data") : root;

            String qrString = firstText(data, "qrString", "qr", "qrCode");
            String md5 = firstText(data, "md5", "md5Hash");
            if (!StringUtils.hasText(qrString) || !StringUtils.hasText(md5)) {
                throw new IllegalStateException("Bakong gateway response missing qrString or md5: " + response.body());
            }

            log.info("Generated Bakong KHQR for bill={} amount={} {} md5={}", billNumber, amount, currency, md5);
            return new KhqrGenerationResult(qrString, md5, amount, currency);
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to call Bakong KHQR gateway at " + endpoint + ": " + ex.getMessage(), ex);
        }
    }

    @Override
    public KhqrPaymentStatus checkPaymentStatus(String md5) {
        if (properties.isMockMode() && mockPayments.containsKey(md5)) {
            Instant createdAt = mockPayments.get(md5);
            boolean ready = Duration.between(createdAt, Instant.now()).getSeconds() >= 4;
            if (ready) {
                log.info("[MOCK MODE] Auto-confirming KHQR payment as PAID for md5={}", md5);
                return new KhqrPaymentStatus(md5, "PAID", "MOCK-TX-" + md5.substring(0, 8).toUpperCase());
            }
            return new KhqrPaymentStatus(md5, "PENDING", null);
        }

        if (isOfficialNbcGateway()) {
            return checkNbcTransactionByMd5(md5);
        }

        String baseUrl = properties.getGatewayUrl().replaceAll("/+$", "");
        String endpoint = baseUrl + "/api/v1/khqr/check-status?md5=" + URLEncoder.encode(md5, StandardCharsets.UTF_8);

        try {
            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(15))
                    .header("Accept", "application/json")
                    .GET();

            applySecretHeaders(reqBuilder);

            HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("Bakong status check returned HTTP {} for md5={}", response.statusCode(), md5);
                return new KhqrPaymentStatus(md5, "PENDING", null);
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode data = root.has("data") && root.get("data").isObject() ? root.get("data") : root;

            String rawStatus = firstText(data, "status", "paymentStatus");
            boolean paidFlag = data.path("paid").asBoolean(false)
                    || "PAID".equalsIgnoreCase(rawStatus)
                    || "SUCCESS".equalsIgnoreCase(rawStatus)
                    || "COMPLETED".equalsIgnoreCase(rawStatus);
            String normalizedStatus = paidFlag
                    ? "PAID"
                    : (StringUtils.hasText(rawStatus) ? rawStatus.toUpperCase() : "PENDING");
            String txHash = firstText(data, "hash", "transactionHash", "externalRef");

            return new KhqrPaymentStatus(md5, normalizedStatus, txHash);
        } catch (Exception ex) {
            log.warn("Bakong payment status check failed for md5={}: {}", md5, ex.getMessage());
            return new KhqrPaymentStatus(md5, "PENDING", null);
        }
    }

    private void applySecretHeaders(HttpRequest.Builder builder) {
        if (StringUtils.hasText(properties.getGatewaySecret())) {
            String secret = properties.getGatewaySecret().trim();
            builder.header("X-Gateway-Secret", secret);
            builder.header("Authorization", "Bearer " + secret);
        }
    }

    private boolean isOfficialNbcGateway() {
        return properties.isNbcApiMode()
                || (properties.getGatewayUrl() != null
                && properties.getGatewayUrl().toLowerCase().contains("nbc.gov.kh"));
    }

    private KhqrPaymentStatus checkNbcTransactionByMd5(String md5) {
        String baseUrl = properties.getGatewayUrl().replaceAll("/+$", "");
        String endpoint = baseUrl + "/v1/check_transaction_by_md5";
        try {
            String json = objectMapper.writeValueAsString(Map.of("md5", md5));
            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
            if (StringUtils.hasText(properties.getGatewaySecret())) {
                reqBuilder.header("Authorization", "Bearer " + properties.getGatewaySecret().trim());
            }
            if (StringUtils.hasText(properties.getRelayKey())) {
                reqBuilder.header("X-Relay-Key", properties.getRelayKey().trim());
            }

            HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("[NBC BAKONG] HTTP {} checking md5={}: {}", response.statusCode(), md5, response.body());
                return new KhqrPaymentStatus(md5, "PENDING", null);
            }

            JsonNode root = objectMapper.readTree(response.body());
            int responseCode = root.path("responseCode").asInt(-1);
            JsonNode data = root.path("data");
            if (responseCode == 0 && data != null && !data.isMissingNode() && !data.isNull()) {
                String txHash = firstText(data, "hash", "externalRef");
                log.info("[NBC BAKONG] Payment PAID for md5={} hash={}", md5, txHash);
                return new KhqrPaymentStatus(md5, "PAID", txHash);
            }
            return new KhqrPaymentStatus(md5, "PENDING", null);
        } catch (Exception ex) {
            log.warn("[NBC BAKONG] Status check failed for md5={}: {}", md5, ex.getMessage());
            return new KhqrPaymentStatus(md5, "PENDING", null);
        }
    }

    /**
     * Generates a valid EMVCo / NBC Bakong KHQR Individual Dynamic QR string with CRC16-CCITT.
     */
    private String buildBakongKhqrString(
            String bakongAccountId,
            String merchantName,
            String merchantCity,
            BigDecimal amount,
            String currency,
            String billNumber
    ) {
        String currencyCode = "KHR".equalsIgnoreCase(currency) ? "116" : "840";
        String formattedAmount = "116".equals(currencyCode)
                ? amount.stripTrailingZeros().toPlainString()
                : amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();

        String merchantInfo = tlv("00", bakongAccountId);
        String additionalData = tlv("01", billNumber);
        long nowMs = System.currentTimeMillis();
        long expiresMs = nowMs + (long) properties.getPaymentPendingWindowMinutes() * 60_000L;
        String timestampTag = tlv("00", String.valueOf(nowMs)) + tlv("01", String.valueOf(expiresMs));

        String payloadWithoutCrc = tlv("00", "01")
                + tlv("01", "12")
                + tlv("29", merchantInfo)
                + tlv("52", "5999")
                + tlv("53", currencyCode)
                + tlv("54", formattedAmount)
                + tlv("58", "KH")
                + tlv("59", merchantName.length() > 25 ? merchantName.substring(0, 25) : merchantName)
                + tlv("60", merchantCity.length() > 15 ? merchantCity.substring(0, 15) : merchantCity)
                + tlv("62", additionalData)
                + tlv("99", timestampTag)
                + "6304";

        return payloadWithoutCrc + crc16Ccitt(payloadWithoutCrc);
    }

    private String tlv(String tag, String value) {
        String safe = value == null ? "" : value;
        return tag + String.format("%02d", safe.length()) + safe;
    }

    private String crc16Ccitt(String input) {
        int crc = 0xFFFF;
        for (byte b : input.getBytes(StandardCharsets.UTF_8)) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                if ((crc & 0x8000) != 0) {
                    crc = ((crc << 1) ^ 0x1021) & 0xFFFF;
                } else {
                    crc = (crc << 1) & 0xFFFF;
                }
            }
        }
        return String.format("%04X", crc);
    }

    private String md5Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            return Long.toHexString(System.nanoTime());
        }
    }

    private String firstText(JsonNode node, String... keys) {
        for (String key : keys) {
            if (node != null && node.hasNonNull(key)) {
                String value = node.get(key).asText("");
                if (StringUtils.hasText(value)) {
                    return value.trim();
                }
            }
        }
        return null;
    }
}
