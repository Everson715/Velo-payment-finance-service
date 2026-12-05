package com.velo.payment.application.usecase.impl;

import com.velo.payment.application.dto.request.WithdrawRequest;
import com.velo.payment.application.dto.response.WalletBalanceResponse;
import com.velo.payment.application.usecase.WalletUseCase;
import com.velo.payment.domain.exception.InsufficientBalanceException;
import com.velo.payment.domain.model.Wallet;
import com.velo.payment.domain.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class WalletUseCaseImpl implements WalletUseCase {

    private final WalletRepository walletRepository;

    public WalletUseCaseImpl(WalletRepository walletRepository) {
        this.walletRepository = walletRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public WalletBalanceResponse getBalance(UUID driverId) {
        Wallet wallet = walletRepository.findByDriverId(driverId)
                .orElseGet(() -> Wallet.builder()
                        .driverId(driverId)
                        .availableBalance(BigDecimal.ZERO)
                        .build());

        return WalletBalanceResponse.builder()
                .driverId(wallet.getDriverId())
                .availableBalance(wallet.getAvailableBalance())
                .build();
    }

    @Override
    @Transactional
    public void withdraw(UUID driverId, WithdrawRequest request) {
        Wallet wallet = walletRepository.findByDriverIdForUpdate(driverId)
                .orElseThrow(() -> new InsufficientBalanceException("Wallet not found"));

        wallet.subtractBalance(request.getAmount());
        walletRepository.save(wallet);
    }

    @Override
    @Transactional
    public void credit(UUID driverId, BigDecimal amount) {
        if (driverId == null) {
            return;
        }
        Wallet wallet = walletRepository.findByDriverIdForUpdate(driverId)
                .orElseGet(() -> Wallet.builder()
                        .driverId(driverId)
                        .availableBalance(BigDecimal.ZERO)
                        .build());
        wallet.addBalance(amount);
        walletRepository.save(wallet);
    }
}
