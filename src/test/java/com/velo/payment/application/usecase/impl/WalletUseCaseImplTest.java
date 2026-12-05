package com.velo.payment.application.usecase.impl;

import com.velo.payment.application.dto.request.WithdrawRequest;
import com.velo.payment.domain.exception.InsufficientBalanceException;
import com.velo.payment.domain.model.Wallet;
import com.velo.payment.domain.repository.WalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletUseCaseImplTest {

    @Mock
    private WalletRepository walletRepository;

    private WalletUseCaseImpl useCase;

    @BeforeEach
    void setUp() {
        useCase = new WalletUseCaseImpl(walletRepository);
    }

    @Test
    void withdrawDecrementsBalanceWithPessimisticLock() {
        UUID driverId = UUID.randomUUID();
        Wallet wallet = Wallet.builder()
                .id(UUID.randomUUID())
                .driverId(driverId)
                .availableBalance(new BigDecimal("50.00"))
                .build();

        WithdrawRequest req = new WithdrawRequest();
        req.setAmount(new BigDecimal("20.00"));

        when(walletRepository.findByDriverIdForUpdate(driverId)).thenReturn(Optional.of(wallet));
        when(walletRepository.save(any(Wallet.class))).thenAnswer(inv -> inv.getArgument(0));

        useCase.withdraw(driverId, req);

        assertEquals(new BigDecimal("30.00"), wallet.getAvailableBalance());
        verify(walletRepository).save(wallet);
    }

    @Test
    void withdrawThrowsWhenBalanceIsInsufficient() {
        UUID driverId = UUID.randomUUID();
        Wallet wallet = Wallet.builder()
                .id(UUID.randomUUID())
                .driverId(driverId)
                .availableBalance(new BigDecimal("5.00"))
                .build();

        WithdrawRequest req = new WithdrawRequest();
        req.setAmount(new BigDecimal("20.00"));

        when(walletRepository.findByDriverIdForUpdate(driverId)).thenReturn(Optional.of(wallet));

        assertThrows(InsufficientBalanceException.class, () -> useCase.withdraw(driverId, req));
        verify(walletRepository, never()).save(any());
    }
}
