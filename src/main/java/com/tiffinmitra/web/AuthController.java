
package com.tiffinmitra.web;

import com.tiffinmitra.model.*;
import com.tiffinmitra.repo.UserRepo;
import com.tiffinmitra.security.JwtUtil;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    record RegisterReq(
            @NotBlank String name,
            @Email String email,
            @Size(min = 8) String password,

            @NotBlank
            @Pattern(
                regexp = "^[6-9][0-9]{9}$",
                message = "Enter a valid 10-digit mobile number"
            )
            String phone,

            Role role,
            String businessName,
            String address,
            String area,
            String city,
            String state,
            String pincode,

            @DecimalMin("-90")
            @DecimalMax("90")
            Double latitude,

            @DecimalMin("-180")
            @DecimalMax("180")
            Double longitude
    ) {}

    record LoginReq(
            @Email String email,
            @NotBlank String password
    ) {}

    private final UserRepo users;
    private final PasswordEncoder enc;
    private final JwtUtil jwt;

    public AuthController(
            UserRepo u,
            PasswordEncoder e,
            JwtUtil j
    ) {
        users = u;
        enc = e;
        jwt = j;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    // ================= REGISTER =================

    @PostMapping("/register")
    public ResponseEntity<?> register(
            @Valid @RequestBody RegisterReq r
    ) {

        if (r.role() == null || r.role() == Role.ADMIN) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", "Role must be CUSTOMER or PROVIDER")
            );
        }

        if (r.role() == Role.PROVIDER &&
                (blank(r.businessName()) ||
                 blank(r.address()) ||
                 blank(r.city()))) {

            return ResponseEntity.badRequest().body(
                    Map.of(
                        "error",
                        "Providers must give business name, address and city"
                    )
            );
        }

        String email = r.email().trim().toLowerCase();

        if (users.findByEmail(email).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(
                    Map.of("error", "Email already registered")
            );
        }

        AppUser u = new AppUser();

        u.setName(r.name());
        u.setEmail(email);
        u.setPassword(enc.encode(r.password()));
        u.setPhone(r.phone());
        u.setRole(r.role());
        u.setBusinessName(r.businessName());

        u.setApproved(r.role() == Role.CUSTOMER);

        if (r.role() == Role.PROVIDER) {
            u.setAddress(r.address());
            u.setArea(r.area());
            u.setCity(r.city());
            u.setState(r.state());
            u.setPincode(r.pincode());
            u.setLatitude(r.latitude());
            u.setLongitude(r.longitude());
        }

        users.save(u);

        return ResponseEntity.status(HttpStatus.CREATED).body(u);
    }

    // ================= LOGIN =================

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @Valid @RequestBody LoginReq r
    ) {

        System.out.println(
            "***** TIFFINMITRA NEW AUTH CONTROLLER HIT *****"
        );

        String email = r.email().trim().toLowerCase();

        System.out.println("LOGIN EMAIL: " + email);

        var u = users.findByEmail(email).orElse(null);

        if (u == null) {

            System.out.println("LOGIN DEBUG: USER NOT FOUND");

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Invalid credentials"));
        }

        System.out.println("========== LOGIN DEBUG ==========");
        System.out.println("USER ID: " + u.getId());
        System.out.println("USER EMAIL: " + u.getEmail());
        System.out.println("USER ROLE: " + u.getRole());
        System.out.println("USER APPROVED: " + u.isApproved());

        boolean passwordMatches =
                enc.matches(r.password(), u.getPassword());

        System.out.println("PASSWORD MATCHES: " + passwordMatches);
        System.out.println("=================================");

        if (!passwordMatches) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Invalid credentials"));
        }

        String userRole = u.getRole().name();

        String token = jwt.create(
                u.getEmail(),
                userRole
        );

        System.out.println("LOGIN SUCCESS");
        System.out.println("GENERATED TOKEN ROLE: " + userRole);

        return ResponseEntity.ok(
                Map.of(
                    "token", token,
                    "role", userRole,
                    "approved", u.isApproved(),
                    "name", u.getName()
                )
        );
    }
}
