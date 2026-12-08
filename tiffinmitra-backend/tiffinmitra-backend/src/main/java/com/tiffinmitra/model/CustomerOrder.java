package com.tiffinmitra.model;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "orders")
@Getter
@Setter
public class CustomerOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Providers see the customer's name only, not their email
    @ManyToOne(optional = false)
    @JsonIgnoreProperties({"email", "address", "pincode", "state", "latitude", "longitude"})
    private AppUser customer;

    @ManyToOne(optional = false)
    private MenuItem menuItem;

    private int quantity;
    private BigDecimal foodAmount;
    private BigDecimal platformFee;
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    private OrderStatus status = OrderStatus.PENDING_PAYMENT;

    private String paymentRef;

    // Gateway order id (Cashfree order id is stored here; the column name is historical)
    private String razorpayOrderId;

    // Kept for the PhonePe code, which is not in use at the moment
    @Column(unique = true)
    private String phonepeOrderId;

    // Refund details, filled in when a paid order is cancelled
    private String refundId;
    private String refundStatus;

    private LocalDateTime createdAt = LocalDateTime.now();
}