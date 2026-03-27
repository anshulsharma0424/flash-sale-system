package com.tcs.prime.flashsale.controller;

import com.tcs.prime.flashsale.service.FlashSaleService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/flash-sale")
public class FlashSaleController {

    private final FlashSaleService flashSaleService;

    public FlashSaleController(FlashSaleService flashSaleService) {
        this.flashSaleService = flashSaleService;
    }

    // Endpoint: POST /api/v1/flash-sale/buy?userId=1&productId=1
    @PostMapping("/buy")
    public ResponseEntity<String> buy(@RequestParam Long userId, @RequestParam Long productId) {
        // The bouncer handles everything instantly!
        String responseMessage = flashSaleService.processFlashSale(userId, productId);

        return ResponseEntity.ok(responseMessage);
    }
}