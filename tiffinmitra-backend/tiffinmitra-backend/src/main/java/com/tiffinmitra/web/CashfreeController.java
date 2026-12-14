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
import java.util.UUID;

@RestController
@RequestMapping("/api/payments")
public class CashfreeController {

    private static final Logger log =
            LoggerFactory.getLogger(CashfreeController.class);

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

        if (o == null || auth == null ||
                !o.getCustomer().getEmail().equalsIgnoreCase(auth.getName())) {
            return null;
        }

        return o;
    }

    /** Verify Cashfree payment status and amount. */
    private boolean confirmIfPaid(CustomerOrder o) {

        if (o.getStatus() == OrderStatus.CONFIRMED) {
            return true;
        }

        if (o.getStatus() == OrderStatus.CANCELLED) {
            log.warn("Payment check for cancelled order {}", o.getId());
            return false;
        }

        if (o.getRazorpayOrderId() == null) {
            return false;
        }

        JsonNode cf = http().get()
                .uri("/orders/{id}", o.getRazorpayOrderId())
                .retrieve()
                .body(JsonNode.class);

        if (cf == null) {
            return false;
        }

        boolean paid =
                "PAID".equals(cf.path("order_status").asText()) &&
                new BigDecimal(cf.path("order_amount").asText("-1"))
                        .compareTo(o.getTotalAmount()) == 0;

        if (paid) {
            o.setPaymentRef(
                    cf.path("cf_order_id").asText(o.getRazorpayOrderId()));
            o.setStatus(OrderStatus.CONFIRMED);
            orders.save(o);
            log.info("Cashfree payment verified for order {}", o.getId());
        }

        return paid;
    }

    // --------------------------------------------------
    // CREATE PAYMENT
    // --------------------------------------------------

    @PostMapping("/create/{orderId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<?> create(
            @PathVariable Long orderId,
            Authentication auth) {

        if (clientId.isBlank() || secret.isBlank()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Cashfree keys are not configured"));
        }

        CustomerOrder o = ownOrder(orderId, auth);

        if (o == null) {
            return ResponseEntity.notFound().build();
        }

        if (o.getStatus() != OrderStatus.PENDING_PAYMENT) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Order is not awaiting payment"));
        }

        String phone = o.getCustomer().getPhone();

        if (phone == null || !phone.matches("[6-9][0-9]{9}")) {
            if (!baseUrl.contains("sandbox")) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Please add a valid mobile number"));
            }

            phone = "9999999999";   // sandbox testing only
        }

        String cfOrderId =
                "tm" + o.getId() + "_" + System.currentTimeMillis();

        try {
            JsonNode cf = http().post()
                    .uri("/orders")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "order_id", cfOrderId,
                            "order_amount", o.getTotalAmount(),
                            "order_currency", "INR",
                            "customer_details", Map.of(
                                    "customer_id", "cust" + o.getCustomer().getId(),
                                    "customer_phone", phone,
                                    "customer_email", o.getCustomer().getEmail(),
                                    "customer_name", o.getCustomer().getName()
                            )
                    ))
                    .retrieve()
                    .body(JsonNode.class);

            String session = cf == null
                    ? ""
                    : cf.path("payment_session_id").asText("");

            if (session.isBlank()) {
                throw new IllegalStateException(
                        "Cashfree did not return a payment session");
            }

            o.setRazorpayOrderId(cfOrderId);
            orders.save(o);

            return ResponseEntity.ok(Map.of(
                    "paymentSessionId", session,
                    "mode", baseUrl.contains("sandbox")
                            ? "sandbox" : "production"
            ));

        } catch (RestClientResponseException e) {
            log.error("Cashfree create failed: {} {}",
                    e.getStatusCode(), e.getResponseBodyAsString());

            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "Cashfree rejected the payment request"));

        } catch (Exception e) {
            log.error("Cashfree create error", e);

            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Unable to create payment"));
        }
    }

    // --------------------------------------------------
    // VERIFY PAYMENT
    // --------------------------------------------------

    @PostMapping("/verify/{orderId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<?> verify(
            @PathVariable Long orderId,
            Authentication auth) {

        CustomerOrder o = ownOrder(orderId, auth);

        if (o == null) {
            return ResponseEntity.notFound().build();
        }

        try {
            return confirmIfPaid(o)
                    ? ResponseEntity.ok(Map.of(
                            "success", true,
                            "orderId", o.getId(),
                            "status", o.getStatus().name()))
                    : ResponseEntity.status(HttpStatus.CONFLICT)
                            .body(Map.of("error", "Payment not completed yet"));

        } catch (RestClientResponseException e) {
            log.error("Cashfree verify failed: {}",
                    e.getResponseBodyAsString());

            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "Could not verify payment"));

        } catch (Exception e) {
            log.error("Cashfree verify error", e);

            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Unable to verify payment"));
        }
    }

    // --------------------------------------------------
    // FULL REFUND
    // Customer: own paid order, only before the kitchen starts preparing.
    // Admin: any paid order.
    // --------------------------------------------------

    @PostMapping("/refund/{orderId}")
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    public ResponseEntity<?> refund(
            @PathVariable Long orderId,
            Authentication auth) {

        if (clientId.isBlank() || secret.isBlank()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Cashfree keys are not configured"));
        }

        boolean isAdmin = auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));

        CustomerOrder o = isAdmin
                ? orders.findById(orderId).orElse(null)
                : ownOrder(orderId, auth);

        if (o == null) {
            return ResponseEntity.notFound().build();
        }

        boolean allowed = isAdmin
                ? o.getStatus() != OrderStatus.PENDING_PAYMENT
                        && o.getStatus() != OrderStatus.CANCELLED
                : o.getStatus() == OrderStatus.CONFIRMED;

        if (!allowed) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error",
                            "Only paid orders that the kitchen has not started can be cancelled with a refund"));
        }

        if (o.getRazorpayOrderId() == null ||
                o.getRazorpayOrderId().isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Cashfree order ID not found"));
        }

        if (o.getRefundId() != null && !o.getRefundId().isBlank()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of(
                            "error", "A refund has already been requested",
                            "refundId", o.getRefundId(),
                            "refundStatus", o.getRefundStatus() == null
                                    ? "UNKNOWN" : o.getRefundStatus()
                    ));
        }

        if (o.getTotalAmount() == null ||
                o.getTotalAmount().compareTo(BigDecimal.ZERO) <= 0) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Invalid refund amount"));
        }

        try {
            // Check that Cashfree has a successful payment.
            JsonNode payments = http().get()
                    .uri("/orders/{id}/payments", o.getRazorpayOrderId())
                    .retrieve()
                    .body(JsonNode.class);

            boolean paymentSuccessful = false;

            if (payments != null && payments.isArray()) {
                for (JsonNode payment : payments) {
                    if ("SUCCESS".equals(
                            payment.path("payment_status").asText())) {
                        paymentSuccessful = true;
                        break;
                    }
                }
            }

            if (!paymentSuccessful) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of(
                                "error",
                                "Cashfree has no successful payment for this order"
                        ));
            }

            // Stable identifiers make a retry of this order idempotent.
            String refundId = "tmrefund" + orderId;

            String idempotencyKey = UUID.nameUUIDFromBytes(
                    ("tiffinmitra-refund-" + orderId)
                            .getBytes(StandardCharsets.UTF_8))
                    .toString();

            JsonNode result = http().post()
                    .uri("/orders/{id}/refunds", o.getRazorpayOrderId())
                    .header("x-idempotency-key", idempotencyKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "refund_amount", o.getTotalAmount(),
                            "refund_id", refundId,
                            "refund_note", "TiffinMitra order refund"
                    ))
                    .retrieve()
                    .body(JsonNode.class);

            String returnedRefundId = result == null
                    ? refundId
                    : result.path("refund_id").asText(refundId);

            String status = result == null
                    ? "PENDING"
                    : result.path("refund_status").asText("PENDING");

            // Cashfree accepted the refund, so the order is cancelled.
            o.setStatus(OrderStatus.CANCELLED);
            o.setRefundId(returnedRefundId);
            o.setRefundStatus(status);
            orders.save(o);

            log.info("Cashfree refund requested for order {}: {}",
                    orderId, returnedRefundId);

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "orderId", orderId,
                    "refundId", returnedRefundId,
                    "refundStatus", status,
                    "refundAmount", o.getTotalAmount(),
                    "message", "Refund request submitted to Cashfree"
            ));

        } catch (RestClientResponseException e) {
            log.error("Cashfree refund failed: {} {}",
                    e.getStatusCode(), e.getResponseBodyAsString());

            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of(
                            "error", "Cashfree rejected the refund request",
                            "gatewayStatus", e.getStatusCode().value()
                    ));

        } catch (Exception e) {
            log.error("Cashfree refund error for order {}", orderId, e);

            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Unable to process refund"));
        }
    }

    // --------------------------------------------------
    // CHECK REFUND STATUS (admin)
    // --------------------------------------------------

    @GetMapping("/refund/{orderId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> refundStatus(@PathVariable Long orderId) {

        CustomerOrder o = orders.findById(orderId).orElse(null);

        if (o == null) {
            return ResponseEntity.notFound().build();
        }

        if (o.getRefundId() == null || o.getRefundId().isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "No refund has been requested"));
        }

        try {
            JsonNode result = http().get()
                    .uri("/orders/{orderId}/refunds/{refundId}",
                            o.getRazorpayOrderId(), o.getRefundId())
                    .retrieve()
                    .body(JsonNode.class);

            String status = result == null
                    ? "UNKNOWN"
                    : result.path("refund_status").asText("UNKNOWN");

            o.setRefundStatus(status);
            orders.save(o);

            return ResponseEntity.ok(Map.of(
                    "orderId", orderId,
                    "refundId", o.getRefundId(),
                    "refundStatus", status
            ));

        } catch (RestClientResponseException e) {
            log.error("Cashfree refund status failed: {}",
                    e.getResponseBodyAsString());

            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "Unable to fetch refund status"));
        }
    }


// --------------------------------------------------
// CUSTOMER CHECK REFUND STATUS
// --------------------------------------------------

@GetMapping("/refund/{orderId}/status")
@PreAuthorize("hasRole('CUSTOMER')")
public ResponseEntity<?> customerRefundStatus(
        @PathVariable Long orderId,
        Authentication auth) {

    // Customer can access only their own order
    CustomerOrder o = ownOrder(orderId, auth);

    if (o == null) {
        return ResponseEntity.notFound().build();
    }

    if (o.getRefundId() == null || o.getRefundId().isBlank()) {
        return ResponseEntity.badRequest()
                .body(Map.of("error", "No refund has been requested"));
    }

    try {
        JsonNode result = http().get()
                .uri("/orders/{orderId}/refunds/{refundId}",
                        o.getRazorpayOrderId(), o.getRefundId())
                .retrieve()
                .body(JsonNode.class);

        String status = result == null
                ? "UNKNOWN"
                : result.path("refund_status").asText("UNKNOWN");

        o.setRefundStatus(status);
        orders.save(o);

        return ResponseEntity.ok(Map.of(
                "orderId", orderId,
                "refundId", o.getRefundId(),
                "refundStatus", status,
                "refundAmount", o.getTotalAmount()
        ));

    } catch (RestClientResponseException e) {
        log.error("Customer refund status failed: {}",
                e.getResponseBodyAsString());

        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("error", "Unable to fetch refund status"));

    } catch (Exception e) {
        log.error("Customer refund status error for order {}", orderId, e);

        return ResponseEntity.internalServerError()
                .body(Map.of("error", "Unable to check refund status"));
    }
}


    // --------------------------------------------------
    // CASHFREE WEBHOOK
    // --------------------------------------------------

    @PostMapping("/webhook")
    public ResponseEntity<String> webhook(
            @RequestBody String body,
            @RequestHeader(value = "x-webhook-signature",
                    required = false) String sig,
            @RequestHeader(value = "x-webhook-timestamp",
                    required = false) String ts) throws Exception {

        if (secret.isBlank() || sig == null || ts == null) {
            return ResponseEntity.badRequest().body("missing");
        }

        Mac mac = Mac.getInstance("HmacSHA256");

        mac.init(new SecretKeySpec(
                secret.getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"));

        String expected = Base64.getEncoder().encodeToString(
                mac.doFinal((ts + body).getBytes(StandardCharsets.UTF_8)));

        if (!MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                sig.getBytes(StandardCharsets.UTF_8))) {
            return ResponseEntity.badRequest().body("invalid signature");
        }

        String cfOrderId = mapper.readTree(body)
                .path("data")
                .path("order")
                .path("order_id")
                .asText("");

        CustomerOrder o = orders.findByRazorpayOrderId(cfOrderId)
                .orElse(null);

        if (o != null) {
            try {
                confirmIfPaid(o);
            } catch (RestClientResponseException e) {
                log.error("Webhook status check failed: {}",
                        e.getStatusCode());
            }
        }

        return ResponseEntity.ok("ok");
    }
}