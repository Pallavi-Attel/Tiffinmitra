package com.tiffinmitra.model;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
@Entity @Getter @Setter
public class MenuItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional = false) private AppUser provider;
    private String dishName;
    private BigDecimal price;
    private LocalDate menuDate;
    private boolean available = true;
}
