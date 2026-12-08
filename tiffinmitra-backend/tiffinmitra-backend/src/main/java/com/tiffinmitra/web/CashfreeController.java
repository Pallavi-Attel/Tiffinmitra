package com.tiffinmitra.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tiffinmitra.model.CustomerOrder;
import com.tiffinmitra.model.OrderStatus;
import com.tiffinmitra.repo.OrderRepo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Map;

/**
 * Cashfree Payment Gateway (sandbox or production, chosen by cashfree.base-url).
 * Flow: create order -> checkout (Cashfree JS SDK in the browser) -> /verify asks Cashfree
 * for the real order status and confirms our order only if PAID for the exact amount.
 * The Cashfree order id is stored in the existing razorpayOrderId column.
 */
@RestController
@RequestMapping("/api/payments")
public class CashfreeController {

    private static final Logger log = LoggerFactory.getLogger(CashfreeController.class);
    private static final String API_VERSION = "2023-08-01";

    private final OrderRepo orders;
    private final ObjectMapper mapper;
    private final String clientId;
    private final String secret;
    private final String baseUrl;

    public CashfreeController(
            OrderRepo orders,
            ObjectMapper mapper,
            @Value("${cashfree.client-id:}") String clientId,
            @Value("${cashfree.client-secret:}") String secret,
            @Value("${cashfree.base-url:https://sandbox.cashfree.com/pg}") String baseUrl) {
        this.orders = orders;
        this.mapper = mapper;
        this.clientId = clientId.trim();
        this.secret = secret.trim();
        this.baseUrl = baseUrl.trim().replaceAll("/+$", "");
    }

    private RestClient http() {
        return RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("x-client-id", clientId)
                .defaultHeader("x-client-secret", secret)
                .defaultHeader("x-api-version", API_VERSION)
                .build();
    }

    private CustomerOrder ownOrder(Long id, Authentication auth) {
        CustomerOrder o = orders.findById(id).orElse(null);
        if (o == null || auth == null || !o.getCustomer().getEmail().equalsIgnoreCase(auth.getName())) return null;
        return o;
    }

    /** Asks Cashfree for the real status; confirms our order only if PAID for the exact amount. */
    private boolean confirmIfPaid(CustomerOrder o) {
        if (o.getStatus() == OrderStatus.CONFIRMED) return true;
        if (o.getStatus() == OrderStatus.CANCELLED) {
            log.warn("Payment check for cancelled order {}: a refund may be needed if it was paid", o.getId());
            return false;
        }
        if (o.getRazorpayOrderId() == null) return false;

        JsonNode cf = http().get().uri("/orders/{id}", o.getRazorpayOrderId())
                .retrieve().body(JsonNode.class);
        if (cf == null) return false;

        boolean paid = "PAID".equals(cf.path("order_status").asText())
                && new BigDecimal(cf.path("order_amount").asText("-1")).compareTo(o.getTotalAmount()) == 0;
        if (paid) {
            o.setPaymentRef(cf.path("cf_order_id").asText(o.getRazorpayOrderId()));
            o.setStatus(OrderStatus.CONFIRMED);
            orders.save(o);
            log.info("Cashfree payment verified for order {}", o.getId());
        }
        return paid;
    }

    @PostMapping("/create/{orderId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<?> create(@PathVariable Long orderId, Authentication auth) {
        if (clientId.isBlank() || secret.isBlank())
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Cashfree keys are not configured on the server"));

        CustomerOrder o = ownOrder(orderId, auth);
        if (o == null) return ResponseEntity.notFound().build();
        if (o.getStatus() != OrderStatus.PENDING_PAYMENT)
            return ResponseEntity.badRequest().body(Map.of("error", "Order is not awaiting payment"));

        // Cashfree needs a valid mobile number. Sandbox falls back to a dummy number; production refuses.
        String phone = o.getCustomer().getPhone();
        if (phone == null || !phone.matches("[6-9][0-9]{9}")) {
            if (!baseUrl.contains("sandbox"))
                return ResponseEntity.badRequest().body(Map.of("error", "Please add a valid 10-digit mobile number to your account before paying"));
            phone = "9999999999";   // sandbox testing only
        }

        String cfOrderId = "tm" + o.getId() + "_" + System.currentTimeMillis();
        try {
            JsonNode cf = http().post().uri("/orders")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "order_id", cfOrderId,
                            "order_amount", o.getTotalAmount(),
                            "order_currency", "INR",
                            "customer_details", Map.of(
                                    "customer_id", "cust" + o.getCustomer().getId(),
                                    "customer_phone", phone,
                                    "customer_email", o.getCustomer().getEmail(),
                                    "customer_name", o.getCustomer().getName())))
                    .retrieve().body(JsonNode.class);

            String session = cf == null ? "" : cf.path("payment_session_id").asText("");
            if (session.isBlank()) throw new IllegalStateException("Cashfree did not return a payment session");

            o.setRazorpayOrderId(cfOrderId);
            orders.save(o);
            return ResponseEntity.ok(Map.of(
                    "paymentSessionId", session,
                    "mode", baseUrl.contains("sandbox") ? "sandbox" : "production"));
        } catch (RestClientResponseException e) {
            log.error("Cashfree create order failed: {} {}", e.getStatusCode(), e.getResponseBodyAsString());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "Cashfree rejected the request (" + e.getStatusCode().value() + ")"));
        } catch (Exception e) {
            log.error("Cashfree create order error", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Unable to create payment"));
        }
    }

    @PostMapping("/verify/{orderId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<?> verify(@PathVariable Long orderId, Authentication auth) {
        CustomerOrder o = ownOrder(orderId, auth);
        if (o == null) return ResponseEntity.notFound().build();
        try {
            return confirmIfPaid(o)
                    ? ResponseEntity.ok(Map.of("success", true, "orderId", o.getId(), "status", o.getStatus().name()))
                    : ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "Payment not completed yet"));
        } catch (RestClientResponseException e) {
            log.error("Cashfree verify failed: {} {}", e.getStatusCode(), e.getResponseBodyAsString());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "Could not check payment with Cashfree"));
        } catch (Exception e) {
            log.error("Cashfree verify error", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Unable to verify payment"));
        }
    }

    /** Public webhook (SecurityConfig permits POST /api/payments/webhook). Signature-checked. */
    @PostMapping("/webhook")
    public ResponseEntity<String> webhook(
            @RequestBody String body,
            @RequestHeader(value = "x-webhook-signature", required = false) String sig,
            @RequestHeader(value = "x-webhook-timestamp", required = false) String ts) throws Exception {
        if (secret.isBlank() || sig == null || ts == null) return ResponseEntity.badRequest().body("missing");

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String expected = Base64.getEncoder().encodeToString(mac.doFinal((ts + body).getBytes(StandardCharsets.UTF_8)));
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), sig.getBytes(StandardCharsets.UTF_8)))
            return ResponseEntity.badRequest().body("invalid signature");

        String cfOrderId = mapper.readTree(body).path("data").path("order").path("order_id").asText("");
        CustomerOrder o = orders.findByRazorpayOrderId(cfOrderId).orElse(null);   // ignores test pings and unknown orders
        if (o != null) {
            try { confirmIfPaid(o); }
            catch (RestClientResponseException e) { log.error("Webhook status check failed: {}", e.getStatusCode()); }
        }
        return ResponseEntity.ok("ok");
    }
}