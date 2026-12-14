package com.tiffinmitra.web;
import com.tiffinmitra.model.*;
import com.tiffinmitra.repo.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
@RestController @RequestMapping("/api/orders")
public class OrderController {
    record OrderReq(@NotNull Long menuItemId, @Min(1) @Max(20) int quantity) {}
    private final OrderRepo orders; private final MenuRepo menus; private final UserRepo users;
    private final BigDecimal fee;
    public OrderController(OrderRepo o, MenuRepo m, UserRepo u, @Value("${app.platform-fee}") BigDecimal fee) {
        orders = o; menus = m; users = u; this.fee = fee;
    }
    @PostMapping @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<?> place(@Valid @RequestBody OrderReq r, Authentication auth) {
        var item = menus.findById(r.menuItemId()).filter(MenuItem::isAvailable).orElse(null);
        if (item == null) return ResponseEntity.badRequest().body(Map.of("error", "Menu item unavailable"));
        var o = new CustomerOrder();
        o.setCustomer(users.findByEmail(auth.getName()).orElseThrow());
        o.setMenuItem(item); o.setQuantity(r.quantity());
        o.setFoodAmount(item.getPrice().multiply(BigDecimal.valueOf(r.quantity())));
        o.setPlatformFee(fee);
        o.setTotalAmount(o.getFoodAmount().add(fee));
        return ResponseEntity.status(HttpStatus.CREATED).body(orders.save(o));
    }
    @GetMapping("/mine") @PreAuthorize("hasRole('CUSTOMER')")
    public List<CustomerOrder> mine(Authentication auth) {
        return orders.findByCustomerId(users.findByEmail(auth.getName()).orElseThrow().getId());
    }
    @GetMapping("/provider") @PreAuthorize("hasRole('PROVIDER')")
    public Map<String, Object> providerDay(@RequestParam(required = false) LocalDate date, Authentication auth) {
        var p = users.findByEmail(auth.getName()).orElseThrow();
        var list = orders.findByMenuItemProviderIdAndMenuItemMenuDateAndStatusIn(
            p.getId(), date != null ? date : LocalDate.now(), List.of(OrderStatus.CONFIRMED, OrderStatus.PREPARING));
        Map<String, Integer> counts = new TreeMap<>();
        list.forEach(o -> counts.merge(o.getMenuItem().getDishName(), o.getQuantity(), Integer::sum));
        return Map.of("orders", list, "mealCounts", counts);
    }
    @PatchMapping("/{id}/status") @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<?> status(@PathVariable Long id, @RequestParam OrderStatus status, Authentication auth) {
        var o = orders.findById(id).orElse(null);
        if (o == null) return ResponseEntity.notFound().build();
        if (!o.getMenuItem().getProvider().getEmail().equals(auth.getName()))
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        if (o.getStatus() != OrderStatus.CONFIRMED && o.getStatus() != OrderStatus.PREPARING)
            return ResponseEntity.badRequest().body(Map.of("error", "Only paid orders can be updated"));
        if (status != OrderStatus.PREPARING && status != OrderStatus.DELIVERED)
            return ResponseEntity.badRequest().body(Map.of("error", "Providers can set PREPARING or DELIVERED"));
        o.setStatus(status);
        return ResponseEntity.ok(orders.save(o));
    }
    @PatchMapping("/{id}/cancel") @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<?> cancel(@PathVariable Long id, Authentication auth) {
        var o = orders.findById(id).orElse(null);
        if (o == null || !o.getCustomer().getEmail().equals(auth.getName()))
            return ResponseEntity.notFound().build();
        if (o.getStatus() != OrderStatus.PENDING_PAYMENT)
            return ResponseEntity.badRequest().body(Map.of("error", "Only unpaid orders can be cancelled here. Paid orders need a refund."));
        o.setStatus(OrderStatus.CANCELLED);
        return ResponseEntity.ok(orders.save(o));
    }
}
