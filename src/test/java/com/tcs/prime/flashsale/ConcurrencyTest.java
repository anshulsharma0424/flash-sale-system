package com.tcs.prime.flashsale;

import com.tcs.prime.flashsale.entity.Product;
import com.tcs.prime.flashsale.repository.OrderRepository;
import com.tcs.prime.flashsale.repository.ProductRepository;
import com.tcs.prime.flashsale.service.FlashSaleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SpringBootTest
public class ConcurrencyTest {

    @Autowired
    private FlashSaleService flashSaleService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    // We will store the auto-generated ID here so we can use it dynamically
    private Long testProductId;

    @BeforeEach
    public void setup() {
        // 1. Clean up old data to ensure a fresh test
        orderRepository.deleteAll();
        productRepository.deleteAll();

        // Flush all Redis keys (DANGER: Only do this in a test environment!)
        redisTemplate.getConnectionFactory().getConnection().serverCommands().flushDb();

        // 2. Create our single iPhone with exactly 100 stock in the DB
        Product iphone = new Product();
//        iphone.setId(1L); // Force ID to 1 for easier testing
        iphone.setName("iPhone 15 Pro");
        iphone.setPrice(new BigDecimal("999.99"));
        iphone.setStock(100);

        // Save the product and immediately re-assign it to capture the new DB-generated ID
        iphone = productRepository.save(iphone);
        testProductId = iphone.getId();

        // Load the stock into Redis using the dynamic ID
        redisTemplate.opsForValue().set("product_stock_" + testProductId, "100");
    }

    @Test
    public void testFlashSaleConcurrency() throws InterruptedException {
        System.out.println("--- STARTING FLASH SALE ATTACK ---");

        int numberOfUsers = 1000;
        ExecutorService executorService = Executors.newFixedThreadPool(200); // 200 parallel threads

        // CountDownLatch ensures all threads start at the EXACT same time
        CountDownLatch latch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(numberOfUsers);

        for (int i = 0; i < numberOfUsers; i++) {
            final long userId = i; // 1000 different users
            executorService.submit(() -> {
                try {
                    latch.await(); // Wait for the green light
                    flashSaleService.processFlashSale(userId, testProductId);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    endLatch.countDown();
                }
            });
        }

        // TURN ON THE GREEN LIGHT! All 1000 threads hit the service simultaneously.
        latch.countDown();

        // Wait for all 1000 web requests to finish
        endLatch.await();
        executorService.shutdown();

        System.out.println("All 1000 user requests processed by Redis.");

        // THE CRITICAL PAUSE
        // Why are we sleeping? Because our DB Worker threads are currently working
        // in the background! The web requests are done, but the database is still
        // catching up. We give it 5 seconds to finish writing all 100 orders.
        System.out.println("Waiting for Async DB Workers to finish writing...");
        Thread.sleep(5000);

        // 4. Check the Final Damage
        Product finalProduct = productRepository.findById(testProductId).get();
        long totalOrders = orderRepository.count();

        System.out.println("--- FINAL REPORT ---");
        System.out.println("Final DB Stock: " + finalProduct.getStock());
        System.out.println("Total Orders Saved: " + totalOrders);

        if (finalProduct.getStock() == 0 && totalOrders == 100) {
            System.out.println("SUCCESS! Perfect data consistency. Zero overselling.");
        } else {
            System.err.println("FAILURE! Data is corrupted.");
        }
    }
}