package com.tcs.prime.flashsale.util;

import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class SnowflakeIdGenerator {

    // Custom Epoch (January 1, 2024). We count time from here to save bits.
    private static final long EPOCH = 1704067200000L;

    private static final long WORKER_ID_BITS = 5L;
    private static final long DATACENTER_ID_BITS = 5L;
    private static final long SEQUENCE_BITS = 12L;

    private static final long MAX_WORKER_ID = ~(-1L << WORKER_ID_BITS);
    private static final long MAX_DATACENTER_ID = ~(-1L << DATACENTER_ID_BITS);

    private static final long WORKER_ID_SHIFT = SEQUENCE_BITS;
    private static final long DATACENTER_ID_SHIFT = SEQUENCE_BITS + WORKER_ID_BITS;
    private static final long TIMESTAMP_LEFT_SHIFT = SEQUENCE_BITS + WORKER_ID_BITS + DATACENTER_ID_BITS;

    private static final long SEQUENCE_MASK = ~(-1L << SEQUENCE_BITS);

    // Hardcoded for this project. In a real distributed system, these are injected via config.
    private long workerId = 1L;
    private long datacenterId = 1L;

    private long sequence = 0L;
    private long lastTimestamp = -1L;

    // The synchronized keyword ensures thread-safety. No two threads can get the same ID.
    public synchronized long nextId() {
        long timestamp = timeGen();

        // If clock went backwards (e.g., NTP server sync issue), throw an error to prevent duplicates
        if (timestamp < lastTimestamp) {
            throw new RuntimeException("Clock moved backwards. Refusing to generate id.");
        }

        if (lastTimestamp == timestamp) {
            // Same millisecond, increment the sequence
            sequence = (sequence + 1) & SEQUENCE_MASK;
            if (sequence == 0) {
                // Sequence exhausted for this millisecond, wait for the next one
                timestamp = tilNextMillis(lastTimestamp);
            }
        } else {
            // Different millisecond, reset sequence
            sequence = 0L;
        }

        lastTimestamp = timestamp;

        // Shift bits into place and combine them using bitwise OR (|)
        return ((timestamp - EPOCH) << TIMESTAMP_LEFT_SHIFT)
                | (datacenterId << DATACENTER_ID_SHIFT)
                | (workerId << WORKER_ID_SHIFT)
                | sequence;
    }

    private long tilNextMillis(long lastTimestamp) {
        long timestamp = timeGen();
        while (timestamp <= lastTimestamp) {
            timestamp = timeGen();
        }
        return timestamp;
    }

    private long timeGen() {
        return System.currentTimeMillis();
    }
}