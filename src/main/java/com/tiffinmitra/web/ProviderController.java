package com.tiffinmitra.web;
import com.tiffinmitra.model.Role;
import com.tiffinmitra.repo.UserRepo;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.Comparator;
import java.util.List;
@RestController @RequestMapping("/api/providers")
public class ProviderController {
    record Nearby(Long id, String businessName, String area, String city, double distanceKm) {}
    private final UserRepo users;
    public ProviderController(UserRepo u) { users = u; }

    @GetMapping("/nearby") @PreAuthorize("hasRole('CUSTOMER')")
    public List<Nearby> nearby(@RequestParam double lat, @RequestParam double lng,
                               @RequestParam(defaultValue = "10") double radiusKm) {
        return users.findByRoleAndApprovedTrue(Role.PROVIDER).stream()
            .filter(p -> p.getLatitude() != null && p.getLongitude() != null)
            .map(p -> new Nearby(p.getId(), p.getBusinessName(), p.getArea(), p.getCity(),
                Math.round(km(lat, lng, p.getLatitude(), p.getLongitude()) * 10) / 10.0))
            .filter(n -> n.distanceKm() <= radiusKm)
            .sorted(Comparator.comparingDouble(Nearby::distanceKm))
            .toList();
    }
    /** Haversine distance in kilometres. */
    private static double km(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1), dLon = Math.toRadians(lon2 - lon1);
        double a = Math.pow(Math.sin(dLat / 2), 2)
            + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLon / 2), 2);
        return 6371 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}