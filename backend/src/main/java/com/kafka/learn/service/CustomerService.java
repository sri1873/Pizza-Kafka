package com.kafka.learn.service;

import com.kafka.learn.dto.CustomerNotification;
import com.kafka.learn.dto.Notification;
import com.kafka.learn.entities.OrderDetails;
import com.kafka.learn.entities.User;
import com.kafka.learn.repositories.RestaurantRepository;
import com.kafka.learn.repositories.UserRepository;
import com.kafka.learn.utils.KafkaTopics;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class CustomerService {


    @Autowired
    private NotificationService notificationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @KafkaListener(topics = KafkaTopics.ORDER_STATUS_EVENTS, groupId = "customer-service-group")
    public void customerOrderUpdate(UUID orderId) {
        OrderDetails order = restaurantRepository.findById(orderId).orElse(null);
        Notification<CustomerNotification> notification = new Notification<>();
        notification.setOrderId(order.getOrderId());
        notification.setMessage("Order Status Updated");
        CustomerNotification data = CustomerNotification.builder().orderStatus(order.getStatus()).lastUpdated(order.getLastUpdated()).build();
        notification.setData(data);
        notificationService.sendNotification(order.getUser().getUserId(), notification);
        System.out.println("Received Message in customer service " + order.toString());
    }

    @Transactional
    public void createUser(UUID userId) {
        userRepository.save(User.builder().build());
    }

}

