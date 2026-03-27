package com.tcs.prime.flashsale.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor
public class Order {

    @Id
    // INTERVIEW POINT: Notice there is NO @GeneratedValue here!
    // We are no longer relying on the database to create our IDs sequentially.
    // We are generating them in-memory and passing them in.
    private Long id;

    private Long userId;

    private Long productId;

    private BigDecimal amount;

    private String status;

    private LocalDateTime orderTime;

    // Updated constructor to accept our custom ID
    public Order(Long id, Long userId, Long productId, BigDecimal amount, String status) {
        this.id = id;
        this.userId = userId;
        this.productId = productId;
        this.amount = amount;
        this.status = status;
        this.orderTime = LocalDateTime.now();
    }
}