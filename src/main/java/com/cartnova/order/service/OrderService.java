
package com.cartnova.order.service;

import com.cartnova.order.model.CreateOrderRequest;
import com.cartnova.order.model.Order;
import com.cartnova.order.model.OrderItem;
import com.cartnova.order.model.OrderStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class OrderService {

    private final ConcurrentHashMap<String, Order> orders =
            new ConcurrentHashMap<>();

    public Order createOrder(CreateOrderRequest request) {

        List<OrderItem> items = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;

        for (CreateOrderRequest.ItemRequest itemRequest : request.getItems()) {

            OrderItem item = new OrderItem(
                    itemRequest.getProductId(),
                    itemRequest.getProductName(),
                    itemRequest.getQuantity(),
                    itemRequest.getUnitPrice()
            );

            items.add(item);
            totalAmount = totalAmount.add(item.getSubtotal());
        }

        LocalDateTime now = LocalDateTime.now();

        Order order = new Order(
                UUID.randomUUID().toString(),
                request.getCustomerId(),
                items,
                totalAmount,
                OrderStatus.CREATED,
                now,
                now
        );

        orders.put(order.getOrderId(), order);

        return order;
    }

    public List<Order> getAllOrders() {

        return orders.values()
                .stream()
                .sorted(Comparator.comparing(Order::getCreatedAt).reversed())
                .toList();
    }

    public Order getOrderById(String orderId) {

        Order order = orders.get(orderId);

        if (order == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Order not found: " + orderId
            );
        }

        return order;
    }

    public Order updateOrderStatus(String orderId, OrderStatus newStatus) {

        Order order = getOrderById(orderId);

        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A cancelled order cannot be updated"
            );
        }

        if (order.getStatus() == OrderStatus.DELIVERED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A delivered order cannot be updated"
            );
        }

        if (newStatus == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Order status is required"
            );
        }

        order.setStatus(newStatus);
        order.setUpdatedAt(LocalDateTime.now());

        return order;
    }

    public Order cancelOrder(String orderId) {

        Order order = getOrderById(orderId);

        if (order.getStatus() == OrderStatus.SHIPPED
                || order.getStatus() == OrderStatus.DELIVERED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Shipped or delivered orders cannot be cancelled"
            );
        }

        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Order is already cancelled"
            );
        }

        order.setStatus(OrderStatus.CANCELLED);
        order.setUpdatedAt(LocalDateTime.now());

        return order;
    }
}
