package com.velo.payment.application.usecase.impl;

import com.velo.payment.application.dto.request.AuthorizeRequest;
import com.velo.payment.application.dto.request.CaptureRequest;
import com.velo.payment.application.dto.request.RefundRequest;
import com.velo.payment.application.dto.response.TransactionResponse;
import com.velo.payment.application.usecase.TransactionUseCase;
import com.velo.payment.application.usecase.WalletUseCase;
import com.velo.payment.domain.exception.BusinessException;
import com.velo.payment.domain.exception.ResourceNotFoundException;
import com.velo.payment.domain.model.Transaction;
import com.velo.payment.domain.model.enums.TransactionStatus;
import com.velo.payment.domain.model.enums.TransactionType;
import com.velo.payment.domain.repository.TransactionRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class TransactionUseCaseImpl implements TransactionUseCase {

    private final TransactionRepository transactionRepository;
    private final WalletUseCase walletUseCase;

    public TransactionUseCaseImpl(TransactionRepository transactionRepository, WalletUseCase walletUseCase) {
        this.transactionRepository = transactionRepository;
        this.walletUseCase = walletUseCase;
    }

    @Override
    @Transactional
    public TransactionResponse authorize(UUID passengerId, AuthorizeRequest request) {
        Optional<Transaction> existing = transactionRepository.findByTripId(request.getTripId());
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        Transaction tx = Transaction.builder()
                .tripId(request.getTripId())
                .passengerId(passengerId)
                .driverId(request.getDriverId())
                .paymentMethodId(request.getPaymentMethodId())
                .amount(request.getAmount())
                .type(TransactionType.CHARGE)
                .status(TransactionStatus.AUTHORIZED)
                .createdAt(LocalDateTime.now())
                .build();

        return toResponse(transactionRepository.save(tx));
    }

    @Override
    @Transactional
    public TransactionResponse capture(UUID callerId, CaptureRequest request, String idempotencyKey) {
        String effectiveKey = (idempotencyKey != null && !idempotencyKey.isBlank())
                ? idempotencyKey
                : request.getTripId().toString();

        Optional<Transaction> byKey = transactionRepository.findByIdempotencyKey(effectiveKey);
        if (byKey.isPresent()) {
            return toResponse(byKey.get());
        }

        Optional<Transaction> existingByTrip = transactionRepository.findByTripId(request.getTripId());
        Transaction tx;
        if (existingByTrip.isPresent()) {
            tx = existingByTrip.get();
            if (tx.getStatus() == TransactionStatus.CAPTURED) {
                return toResponse(tx);
            }
            if (tx.getStatus() != TransactionStatus.AUTHORIZED) {
                throw new BusinessException("Transaction cannot be captured in status: " + tx.getStatus());
            }
            tx.setAmount(request.getAmount());
            tx.setIdempotencyKey(effectiveKey);
            tx.complete();
        } else {
            UUID driverId = request.getDriverId() != null ? request.getDriverId() : callerId;
            tx = Transaction.builder()
                    .tripId(request.getTripId())
                    .passengerId(request.getPassengerId())
                    .driverId(driverId)
                    .amount(request.getAmount())
                    .type(TransactionType.CHARGE)
                    .status(TransactionStatus.CAPTURED)
                    .idempotencyKey(effectiveKey)
                    .createdAt(LocalDateTime.now())
                    .build();
        }

        Transaction saved = transactionRepository.save(tx);
        walletUseCase.credit(saved.getDriverId(), saved.getAmount());
        return toResponse(saved);
    }

    @Override
    @Transactional
    public TransactionResponse refund(UUID callerId, boolean isAdmin, RefundRequest request) {
        Transaction tx = transactionRepository.findByTripId(request.getTripId())
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found for trip " + request.getTripId()));

        boolean isOwner = callerId.equals(tx.getPassengerId()) || callerId.equals(tx.getDriverId());
        if (!isAdmin && !isOwner) {
            throw new AccessDeniedException("IDOR: You do not have permission to refund this transaction");
        }
        if (tx.getStatus() != TransactionStatus.CAPTURED) {
            throw new BusinessException("Only captured transactions can be refunded");
        }

        tx.setStatus(TransactionStatus.REFUNDED);
        tx.setType(TransactionType.REFUND);
        return toResponse(transactionRepository.save(tx));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransactionResponse> getHistory(UUID userId) {
        return transactionRepository.findByUserId(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionResponse getReceipt(UUID userId, boolean isAdmin, UUID tripId) {
        Transaction tx = transactionRepository.findByTripId(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Receipt not found for trip " + tripId));

        boolean isOwner = userId.equals(tx.getPassengerId()) || userId.equals(tx.getDriverId());
        if (!isAdmin && !isOwner) {
            throw new AccessDeniedException("IDOR: You do not have permission to view this receipt");
        }
        return toResponse(tx);
    }

    private TransactionResponse toResponse(Transaction tx) {
        return TransactionResponse.builder()
                .id(tx.getId())
                .tripId(tx.getTripId())
                .amount(tx.getAmount())
                .status(tx.getStatus())
                .type(tx.getType())
                .build();
    }
}
