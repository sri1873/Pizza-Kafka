package com.kafka.learn.entities;

import jakarta.persistence.*;
import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Builder
@Data
@Entity
@Table(name = "ride")
public class Ride {
    double latitude;
    double longitude;
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID rideId;
    @OneToOne(fetch = FetchType.LAZY)
    private OrderDetails currentOrder;
    @ManyToOne(fetch = FetchType.LAZY)
    private Rider rider;
}
