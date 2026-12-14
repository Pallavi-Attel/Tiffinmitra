package com.tiffinmitra.model;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name = "users") @Getter @Setter
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String name;
    @Column(unique = true, nullable = false) private String email;
    @JsonIgnore private String password;
    @JsonIgnore private String phone;   // 10-digit Indian mobile, never sent to the browser
    @Enumerated(EnumType.STRING) private Role role;
    private String businessName;
    private boolean approved;
    // Provider kitchen location (null for customers and admins)
    private String address;
    private String area;
    private String city;
    private String state;
    private String pincode;
    private Double latitude;
    private Double longitude;
}