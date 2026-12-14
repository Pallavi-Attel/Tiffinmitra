
package com.tiffinmitra;

import com.tiffinmitra.model.CustomerOrder;
import com.tiffinmitra.model.OrderStatus;
import com.tiffinmitra.repo.OrderRepo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class OrderExpiryJob {

    private static final Logger log =
            LoggerFactory.getLogger(OrderExpiryJob.class);

    private final OrderRepo orders;

    public OrderExpiryJob(OrderRepo orders) {
        this.orders = orders;
    }

    // Check pending payments every minute
    @Scheduled(fixedRate = 60000)
    @Transactional
    public void expirePendingOrders() {

        try {

            // Orders older than 20 minutes
            LocalDateTime expiryTime =
                    LocalDateTime.now().minusMinutes(20);

            // Find expired pending-payment orders
            List<CustomerOrder> expiredOrders =
                    orders.findByStatusAndCreatedAtBefore(
                            OrderStatus.PENDING_PAYMENT,
                            expiryTime
                    );

                       // Leave orders alone if a payment attempt has started in the last 2 hours
            LocalDateTime attemptCutoff = LocalDateTime.now().minusHours(2);
            expiredOrders = expiredOrders.stream()
                    .filter(o -> o.getRazorpayOrderId() == null || o.getCreatedAt().isBefore(attemptCutoff))
                    .toList();

            if (expiredOrders.isEmpty()) {
                return;
            }

            // Cancel expired orders
            expiredOrders.forEach(order -> {
                order.setStatus(OrderStatus.CANCELLED);
            });

            // Save updated orders
            orders.saveAll(expiredOrders);

            log.info(
                    "{} expired pending-payment orders cancelled",
                    expiredOrders.size()
            );

        } catch (Exception e) {

            log.error(
                    "Error while expiring pending orders",
                    e
            );
        }
    }
}
