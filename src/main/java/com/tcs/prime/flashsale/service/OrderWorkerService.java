package com.tcs.prime.flashsale.service;

import com.tcs.prime.flashsale.entity.Order;
import com.tcs.prime.flashsale.entity.Product;
import com.tcs.prime.flashsale.repository.OrderRepository;
import com.tcs.prime.flashsale.repository.ProductRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderWorkerService {

    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;

    public OrderWorkerService(ProductRepository productRepository, OrderRepository orderRepository) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
    }

    // The @Async annotation hands this method off to our "DB-Worker-" threads.
    // The web thread that called this method instantly returns to the user.
    @Async
    @Transactional
    public void createOrderAndSyncDb(long orderId, long userId, long productId) {
        try {
            // 1. We lock the DB row. Even though Redis handled the rush,
            // we still want strict DB consistency when writing the final record.
            Product product = productRepository.findByIdLocked(productId)
                    .orElseThrow(() -> new RuntimeException("Product not found in DB"));

            // 2. Sync the stock in MySQL
            product.setStock(product.getStock() - 1);
            productRepository.save(product);

            // 3. Save the order using the Snowflake ID we passed in
            Order order = new Order(orderId, userId, productId, product.getPrice(), "SUCCESS");
            orderRepository.save(order);

            // Print statement so we can watch the threads work in the console!
            System.out.println("[Worker] Order " + orderId + " saved to DB by " + Thread.currentThread().getName());

        } catch (Exception e) {
            System.err.println("[Worker] Failed to save order " + orderId + ": " + e.getMessage());
            // If the DB crashes, we would ideally send this to a Message Queue (like RabbitMQ)
            // or a "Dead Letter Queue" to retry later so we don't lose the order.
        }
    }
}