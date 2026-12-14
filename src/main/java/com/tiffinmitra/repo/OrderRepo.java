package com.tiffinmitra.repo;
import com.tiffinmitra.model.CustomerOrder;
import com.tiffinmitra.model.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
public interface OrderRepo extends JpaRepository<CustomerOrder, Long> {
    List<CustomerOrder> findByCustomerId(Long id);
    List<CustomerOrder> findByMenuItemProviderIdAndMenuItemMenuDateAndStatusIn(Long pid, LocalDate d, Collection<OrderStatus> s);
    Optional<CustomerOrder> findByRazorpayOrderId(String razorpayOrderId);
    List<CustomerOrder> findByStatusAndCreatedAtBefore(OrderStatus status, LocalDateTime before);
}