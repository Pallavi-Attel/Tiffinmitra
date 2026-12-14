package com.tiffinmitra.repo;
import com.tiffinmitra.model.MenuItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
public interface MenuRepo extends JpaRepository<MenuItem, Long> {
    List<MenuItem> findByMenuDateAndAvailableTrue(LocalDate d);
    List<MenuItem> findByProviderId(Long id);
}