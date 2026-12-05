package com.velo.payment.infrastructure.persistence.adapter;

import com.velo.payment.domain.model.Transaction;
import com.velo.payment.domain.repository.TransactionRepository;
import com.velo.payment.infrastructure.persistence.entity.TransactionEntity;
import com.velo.payment.infrastructure.persistence.repository.SpringDataTransactionRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class TransactionRepositoryAdapter implements TransactionRepository {

    private final SpringDataTransactionRepository jpaRepository;

    public TransactionRepositoryAdapter(SpringDataTransactionRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<Transaction> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<Transaction> findByTripId(UUID tripId) {
        return jpaRepository.findByTripId(tripId).map(this::toDomain);
    }

    @Override
    public Optional<Transaction> findByIdempotencyKey(String idempotencyKey) {
        return jpaRepository.findByIdempotencyKey(idempotencyKey).map(this::toDomain);
    }

    @Override
    public List<Transaction> findByUserId(UUID userId) {
        return jpaRepository.findByDriverIdOrPassengerId(userId, userId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Transaction save(Transaction domain) {
        TransactionEntity entity = TransactionEntity.builder()
                .id(domain.getId())
                .tripId(domain.getTripId())
                .passengerId(domain.getPassengerId())
                .driverId(domain.getDriverId())
                .paymentMethodId(domain.getPaymentMethodId())
                .amount(domain.getAmount())
                .type(domain.getType())
                .status(domain.getStatus())
                .idempotencyKey(domain.getIdempotencyKey())
                .createdAt(domain.getCreatedAt() != null ? domain.getCreatedAt() : LocalDateTime.now())
                .build();
        return toDomain(jpaRepository.save(entity));
    }

    private Transaction toDomain(TransactionEntity entity) {
        return Transaction.builder()
                .id(entity.getId())
                .tripId(entity.getTripId())
                .passengerId(entity.getPassengerId())
                .driverId(entity.getDriverId())
                .paymentMethodId(entity.getPaymentMethodId())
                .amount(entity.getAmount())
                .type(entity.getType())
                .status(entity.getStatus())
                .idempotencyKey(entity.getIdempotencyKey())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
