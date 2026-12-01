package com.kafka.learn.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CustomerNotification {
    private OrderStatus orderStatus;
    private Instant lastUpdated;

}
