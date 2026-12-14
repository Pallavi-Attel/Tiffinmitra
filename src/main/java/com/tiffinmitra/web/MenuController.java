
package com.tiffinmitra.web;

import com.tiffinmitra.model.*;
import com.tiffinmitra.repo.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/menus")
public class MenuController {

    record MenuReq(
        @NotBlank String dishName,
        @DecimalMin("1") BigDecimal price,
        @NotNull LocalDate menuDate
    ) {}

    private final MenuRepo menus;
    private final UserRepo users;

    public MenuController(MenuRepo m, UserRepo u) {
        menus = m;
        users = u;
    }

    // Get all available menus when no date is specified
    @GetMapping
    public List<MenuItem> byDate(
        @RequestParam(required = false) LocalDate date
    ) {
        if (date != null) {
            return menus.findByMenuDateAndAvailableTrue(date);
        }

        return menus.findAll()
            .stream()
            .filter(MenuItem::isAvailable)
            .toList();
    }

    @PostMapping
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<?> add(
        @Valid @RequestBody MenuReq r,
        Authentication auth
    ) {
        var p = users.findByEmail(auth.getName()).orElseThrow();

        if (!p.isApproved()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("error", "Provider not approved yet"));
        }

        var m = new MenuItem();
        m.setProvider(p);
        m.setDishName(r.dishName());
        m.setPrice(r.price());
        m.setMenuDate(r.menuDate());

        return ResponseEntity.status(HttpStatus.CREATED)
            .body(menus.save(m));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('PROVIDER')")
    public List<MenuItem> mine(Authentication auth) {
        return menus.findByProviderId(
            users.findByEmail(auth.getName()).orElseThrow().getId()
        );
    }
}
