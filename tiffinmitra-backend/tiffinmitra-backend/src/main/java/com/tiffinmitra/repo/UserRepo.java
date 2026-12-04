package com.tiffinmitra.repo;
import com.tiffinmitra.model.AppUser;
import com.tiffinmitra.model.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface UserRepo extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmail(String email);
    List<AppUser> findByRoleAndApprovedTrue(Role role);
}