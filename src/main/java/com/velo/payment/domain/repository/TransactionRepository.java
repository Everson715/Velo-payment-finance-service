package com.velo.payment.domain.repository;

import com.velo.payment.domain.model.Transaction;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransactionRepository {
    Optional<Transaction> findById(UUID id);
    Optional<Transaction> findByTripId(UUID tripId);
    Optional<Transaction> findByIdempotencyKey(String idempotencyKey);
    List<Transaction> findByUserId(UUID userId);
    Transaction save(Transaction transaction);
}
