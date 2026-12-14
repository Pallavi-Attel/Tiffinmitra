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
@RestController @RequestMapping("/api/auth")
public class AuthController {
    record RegisterReq(@NotBlank String name, @Email String email, @Size(min = 8) String password,
                       @NotBlank @Pattern(regexp = "^[6-9][0-9]{9}$", message = "Enter a valid 10-digit mobile number") String phone,
                       Role role, String businessName,
                       String address, String area, String city, String state, String pincode,
                       @DecimalMin("-90") @DecimalMax("90") Double latitude,
                       @DecimalMin("-180") @DecimalMax("180") Double longitude) {}
    record LoginReq(@Email String email, @NotBlank String password) {}
    private final UserRepo users; private final PasswordEncoder enc; private final JwtUtil jwt;
    public AuthController(UserRepo u, PasswordEncoder e, JwtUtil j) { users = u; enc = e; jwt = j; }
    private static boolean blank(String s) { return s == null || s.isBlank(); }
    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterReq r) {
        if (r.role() == null || r.role() == Role.ADMIN)
            return ResponseEntity.badRequest().body(Map.of("error", "Role must be CUSTOMER or PROVIDER"));
        if (r.role() == Role.PROVIDER && (blank(r.businessName()) || blank(r.address()) || blank(r.city())))
            return ResponseEntity.badRequest().body(Map.of("error", "Providers must give business name, address and city"));
        if (users.findByEmail(r.email()).isPresent())
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "Email already registered"));
        var u = new AppUser();
        u.setName(r.name()); u.setEmail(r.email()); u.setPassword(enc.encode(r.password()));
        u.setPhone(r.phone());
        u.setRole(r.role()); u.setBusinessName(r.businessName());
        u.setApproved(r.role() == Role.CUSTOMER);
        if (r.role() == Role.PROVIDER) {   // location is stored for providers only
            u.setAddress(r.address()); u.setArea(r.area()); u.setCity(r.city());
            u.setState(r.state()); u.setPincode(r.pincode());
            u.setLatitude(r.latitude()); u.setLongitude(r.longitude());
        }
        users.save(u);
        return ResponseEntity.status(HttpStatus.CREATED).body(u);
    }
@PostMapping("/login")
public ResponseEntity<?> login(@Valid @RequestBody LoginReq r) {

    String email = r.email().trim();

    var u = users.findByEmail(email).orElse(null);

    if (u == null) {
        System.out.println("LOGIN DEBUG: USER NOT FOUND");
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", "Invalid credentials"));
    }

    boolean passwordMatches = enc.matches(r.password(), u.getPassword());

    System.out.println("LOGIN DEBUG: USER FOUND");
    System.out.println("LOGIN DEBUG: PASSWORD MATCHES = " + passwordMatches);

    if (!passwordMatches) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", "Invalid credentials"));
    }

    return ResponseEntity.ok(Map.of(
            "token", jwt.create(u.getEmail(), u.getRole().name()),
            "role", u.getRole(),
            "approved", u.isApproved(),
            "name", u.getName()
    ));
}
}