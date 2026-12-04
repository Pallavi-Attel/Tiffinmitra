package com.tiffinmitra.web;
import com.tiffinmitra.model.*;
import com.tiffinmitra.repo.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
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
    /** TEMPORARY manual confirmation. Replace with Razorpay webhook verification before launch. */
    @PatchMapping("/orders/{id}/confirm-payment")
    public ResponseEntity<?> confirm(@PathVariable Long id, @RequestParam String paymentRef) {
        return orders.findById(id).map(o -> {
            o.setStatus(OrderStatus.CONFIRMED); o.setPaymentRef(paymentRef);
            return ResponseEntity.ok(orders.save(o));
        }).orElse(ResponseEntity.notFound().build());
    }
}