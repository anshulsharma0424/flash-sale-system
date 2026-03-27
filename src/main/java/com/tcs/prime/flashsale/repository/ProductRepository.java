package com.tcs.prime.flashsale.repository;

import com.tcs.prime.flashsale.entity.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    // INTERVIEW POINT: Pessimistic Write Lock
    // This translates to "SELECT ... FOR UPDATE" in MySQL.
    // Why do we need this if Redis is handling the rush?
    // Because our Async Worker might have 50 threads running at once.
    // If two worker threads try to save an order for Product ID 1 at the exact same millisecond,
    // this lock forces one thread to wait for the other to finish updating the stock first.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdLocked(@Param("id") Long id);
}