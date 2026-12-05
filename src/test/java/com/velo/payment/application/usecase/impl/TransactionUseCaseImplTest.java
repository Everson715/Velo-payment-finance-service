package com.velo.payment.application.usecase.impl;

import com.velo.payment.application.dto.request.AuthorizeRequest;
import com.velo.payment.application.dto.request.CaptureRequest;
import com.velo.payment.application.dto.response.TransactionResponse;
import com.velo.payment.application.usecase.WalletUseCase;
import com.velo.payment.domain.model.Transaction;
import com.velo.payment.domain.model.enums.TransactionStatus;
import com.velo.payment.domain.model.enums.TransactionType;
import com.velo.payment.domain.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionUseCaseImplTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private WalletUseCase walletUseCase;

    private TransactionUseCaseImpl useCase;

    @BeforeEach
    void setUp() {
        useCase = new TransactionUseCaseImpl(transactionRepository, walletUseCase);
    }

    @Test
    void authorizeCreatesAuthorizedTransaction() {
        UUID passengerId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        UUID pmId = UUID.randomUUID();

        AuthorizeRequest req = new AuthorizeRequest();
        req.setTripId(tripId);
        req.setDriverId(driverId);
        req.setPaymentMethodId(pmId);
        req.setAmount(new BigDecimal("25.00"));

        when(transactionRepository.findByTripId(tripId)).thenReturn(Optional.empty());
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction tx = inv.getArgument(0);
            tx.setId(UUID.randomUUID());
            return tx;
        });

        TransactionResponse res = useCase.authorize(passengerId, req);
        assertEquals(TransactionStatus.AUTHORIZED, res.getStatus());
        assertEquals(tripId, res.getTripId());
        assertEquals(new BigDecimal("25.00"), res.getAmount());
    }

    @Test
    void captureIsIdempotentWhenKeyAlreadyProcessed() {
        UUID tripId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();

        Transaction existing = Transaction.builder()
                .id(UUID.randomUUID())
                .tripId(tripId)
                .driverId(driverId)
                .amount(new BigDecimal("20.00"))
                .status(TransactionStatus.CAPTURED)
                .type(TransactionType.CHARGE)
                .idempotencyKey("idem-1")
                .build();

        CaptureRequest req = new CaptureRequest();
        req.setTripId(tripId);
        req.setAmount(new BigDecimal("20.00"));

        when(transactionRepository.findByIdempotencyKey("idem-1")).thenReturn(Optional.of(existing));

        TransactionResponse res = useCase.capture(driverId, req, "idem-1");
        assertEquals(TransactionStatus.CAPTURED, res.getStatus());
        verify(walletUseCase, never()).credit(any(), any());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void getReceiptBlocksIdorForUnrelatedUser() {
        UUID tripId = UUID.randomUUID();
        Transaction tx = Transaction.builder()
                .id(UUID.randomUUID())
                .tripId(tripId)
                .passengerId(UUID.randomUUID())
                .driverId(UUID.randomUUID())
                .amount(new BigDecimal("18.00"))
                .status(TransactionStatus.CAPTURED)
                .type(TransactionType.CHARGE)
                .build();

        when(transactionRepository.findByTripId(tripId)).thenReturn(Optional.of(tx));

        assertThrows(AccessDeniedException.class,
                () -> useCase.getReceipt(UUID.randomUUID(), false, tripId));
    }
}
