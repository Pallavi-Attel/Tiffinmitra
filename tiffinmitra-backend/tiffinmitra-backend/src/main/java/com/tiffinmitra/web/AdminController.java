package com.tiffinmitra.web;
import com.tiffinmitra.model.*;
import com.tiffinmitra.repo.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.*;
@RestController @RequestMapping("/api/admin") @PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final UserRepo users; private final OrderRepo orders;
    public AdminController(UserRepo u, OrderRepo o) { users = u; orders = o; }

    @GetMapping("/providers/pending")
    public List<AppUser> pending() {
        return users.findAll().stream().filter(u -> u.getRole() == Role.PROVIDER && !u.isApproved()).toList();
    }
    @PatchMapping("/providers/{id}/approve")
    public ResponseEntity<?> approve(@PathVariable Long id) {
        return users.findById(id).map(u -> { u.setApproved(true); return ResponseEntity.ok(users.save(u)); })
            .orElse(ResponseEntity.notFound().build());
    }

    /** Platform numbers. Revenue is gross: payment-gateway charges are not deducted. */
    @GetMapping("/stats")
    public Map<String, Object> stats() {
        var all = orders.findAll();
        var paid = all.stream().filter(o -> o.getStatus() == OrderStatus.CONFIRMED
            || o.getStatus() == OrderStatus.PREPARING || o.getStatus() == OrderStatus.DELIVERED).toList();
        BigDecimal fees = paid.stream().map(CustomerOrder::getPlatformFee).filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal food = paid.stream().map(CustomerOrder::getFoodAmount).filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        long unpaid = all.stream().filter(o -> o.getStatus() == OrderStatus.PENDING_PAYMENT).count();
        long cancelled = all.stream().filter(o -> o.getStatus() == OrderStatus.CANCELLED).count();
        long kitchens = users.findAll().stream().filter(u -> u.getRole() == Role.PROVIDER && u.isApproved()).count();
        return Map.of("paidOrders", paid.size(), "platformRevenue", fees, "foodSales", food,
            "unpaidOrders", unpaid, "cancelledOrders", cancelled, "approvedKitchens", kitchens);
    }
}