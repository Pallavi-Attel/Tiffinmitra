
package com.tiffinmitra.model;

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

    @ManyToOne(optional = false)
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

    // Existing Razorpay integration field
    private String razorpayOrderId;

    // New PhonePe integration field
    @Column(unique = true)
    private String phonepeOrderId;

    private LocalDateTime createdAt = LocalDateTime.now();
}
