package com.tcs.prime.flashsale.service;

import com.tcs.prime.flashsale.util.SnowflakeIdGenerator;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

@Service
public class FlashSaleService {

    private final StringRedisTemplate redisTemplate;
    private final SnowflakeIdGenerator idGenerator;
    private final OrderWorkerService orderWorkerService;

    // This is our atomic Lua script.
    // It checks if the user bought it, then checks stock, then updates both.
    private static final String LUA_SCRIPT =
            "if redis.call('EXISTS', KEYS[2]) == 1 then " +
                    "   return -1; " + // -1 means User already purchased
                    "end; " +
                    "local stock = tonumber(redis.call('GET', KEYS[1])); " +
                    "if stock == nil or stock <= 0 then " +
                    "   return 0; " +  // 0 means Out of Stock
                    "end; " +
                    "redis.call('DECR', KEYS[1]); " +
                    "redis.call('SET', KEYS[2], '1'); " +
                    "return 1;";       // 1 means Success!

    public FlashSaleService(StringRedisTemplate redisTemplate, SnowflakeIdGenerator idGenerator, OrderWorkerService orderWorkerService) {
        this.redisTemplate = redisTemplate;
        this.idGenerator = idGenerator;
        this.orderWorkerService = orderWorkerService;
    }

    public String processFlashSale(Long userId, Long productId) {
        String stockKey = "product_stock_" + productId;
        String userPurchaseKey = "user_purchase_" + productId + "_" + userId;

        // 1. Prepare the Lua Script execution
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptText(LUA_SCRIPT);
        script.setResultType(Long.class);

        // Keys to pass to the script (KEYS[1] and KEYS[2] in the script)
        List<String> keys = Arrays.asList(stockKey, userPurchaseKey);

        // 2. Execute the script atomically in Redis
        Long result = redisTemplate.execute(script, keys);

        // 3. Handle the result instantly
        if (result != null && result == 1L) {
            // SUCCESS!
            // Generate the fast Order ID
            long orderId = idGenerator.nextId();

            // TODO: Send to Async Worker to save to MySQL in the background (DONE BELOW)
            // 3. Fire and forget! Send to the background worker.
            orderWorkerService.createOrderAndSyncDb(orderId, userId, productId);

            return "Success! Your Order ID is: " + orderId;

        } else if (result != null && result == -1L) {
            return "Failed: Limit 1 item per customer.";
        } else {
            return "Failed: Item is completely SOLD OUT.";
        }
    }
}