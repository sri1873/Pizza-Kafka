package com.kafka.learn.service;

import com.kafka.learn.dto.Notification;
import com.kafka.learn.dto.OrderStatus;
import com.kafka.learn.dto.RiderNotification;
import com.kafka.learn.entities.Address;
import com.kafka.learn.entities.OrderDetails;
import com.kafka.learn.entities.Rider;
import com.kafka.learn.repositories.RestaurantRepository;
import com.kafka.learn.repositories.RiderRepository;
import com.kafka.learn.utils.KafkaTopics;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.geo.Point;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class RiderService {
//    TODO
//      Driver Assignment
//      Driver Location Tracking
//      Driver accepts or rejects order

    private final Point restaurantLocation = new Point(-6.2603, 53.3498);
    @Autowired
    private KafkaTemplate<String, UUID> kafkaTemplate;
    @Autowired
    private RiderLocationService riderLocationService;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private RiderRepository riderRepository;
    @Autowired
    private RestaurantRepository restaurantRepository;

    @KafkaListener(topics = KafkaTopics.RIDER_EVENTS, groupId = "rider-service-group")
    public void consume(UUID orderId) {
        OrderDetails order = restaurantRepository.findById(orderId).orElse(null);
        Notification<RiderNotification> notification = new Notification<>();
        notification.setOrderId(order.getOrderId());
        notification.setMessage("New Order Assignment");
        Address deliveryAddress = order.getDeliveryAddress();
        RiderNotification data = new RiderNotification();
//        data.setAddressLine1(deliveryAddress.getAddressLine1());
//        data.setStreet(deliveryAddress.getStreet());
//        data.setCity(deliveryAddress.getCity());
        notification.setData(data);
        List<UUID> nearbyRiders = riderLocationService.findNearbyRiders(restaurantLocation, 5.0);
        for (UUID riderId : nearbyRiders) {
            if (restaurantRepository.findByRiderIdAndStatusNot(riderId).isEmpty()) {
                notificationService.sendNotification(riderId, notification);
            }
        }
    }

    public void acceptOrder(UUID orderId, UUID riderId) {
        OrderDetails order = restaurantRepository.findById(orderId).orElse(null);
        Rider rider = riderRepository.findByRiderId(riderId).orElse(null);
        rider.setAssigned(true);
        order.setRider(rider);
        order.setStatus(OrderStatus.RIDER_ASSIGNED);
        order.setLastUpdated(Instant.now());
        riderRepository.save(rider);
        restaurantRepository.save(order);
        kafkaTemplate.send(KafkaTopics.ORDER_STATUS_EVENTS, "orderId", order.getOrderId());
    }

    public void rejectOrder(UUID orderId) {
//        CompletableFuture<Boolean> future = pendingResponses.get(orderId);
//        if (future != null) {
//            future.complete(false); // unblocks the waiting assignRider loop
//        }
    }

    public void deliverOrder(UUID orderId) {

        Optional<OrderDetails> orderDetailsOptional = restaurantRepository.findById(orderId);
        if (orderDetailsOptional.isPresent()) {
            OrderDetails orderDetails = orderDetailsOptional.get();
            orderDetails.setStatus(OrderStatus.DELIVERED);
            orderDetails.setLastUpdated(Instant.now());
            orderDetails.getRider().setAssigned(false);
            restaurantRepository.save(orderDetails);
            riderRepository.save(orderDetails.getRider());
            kafkaTemplate.send(KafkaTopics.ORDER_STATUS_EVENTS, "orderId", orderDetails.getOrderId());
        }
    }

    public void pickupOrder(UUID orderId) {
        Optional<OrderDetails> orderDetailsOptional = restaurantRepository.findById(orderId);
        if (orderDetailsOptional.isPresent()) {
            OrderDetails orderDetails = orderDetailsOptional.get();
            orderDetails.setStatus(OrderStatus.OUT_FOR_DELIVERY);
            orderDetails.setLastUpdated(Instant.now());
            restaurantRepository.save(orderDetails);
            kafkaTemplate.send(KafkaTopics.ORDER_STATUS_EVENTS, "orderId", orderDetails.getOrderId());
        }
    }

    public boolean riderAssigned(UUID riderId) {
        Optional<Rider> byRiderId = riderRepository.findByRiderId(riderId);
        return byRiderId.isPresent() && byRiderId.get().isAssigned();
    }
}
