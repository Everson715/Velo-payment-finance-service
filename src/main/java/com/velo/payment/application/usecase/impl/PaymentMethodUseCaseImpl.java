package com.velo.payment.application.usecase.impl;

import com.velo.payment.application.dto.request.CreatePaymentMethodRequest;
import com.velo.payment.application.dto.response.PaymentMethodResponse;
import com.velo.payment.application.usecase.PaymentMethodUseCase;
import com.velo.payment.domain.exception.ResourceNotFoundException;
import com.velo.payment.domain.model.PaymentMethod;
import com.velo.payment.domain.repository.PaymentMethodRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class PaymentMethodUseCaseImpl implements PaymentMethodUseCase {

    private final PaymentMethodRepository paymentMethodRepository;

    public PaymentMethodUseCaseImpl(PaymentMethodRepository paymentMethodRepository) {
        this.paymentMethodRepository = paymentMethodRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentMethodResponse> getPaymentMethods(UUID userId) {
        return paymentMethodRepository.findByUserId(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public PaymentMethodResponse addPaymentMethod(UUID userId, CreatePaymentMethodRequest request) {
        PaymentMethod method = PaymentMethod.builder()
                .driverId(userId)
                .token(request.getGatewayToken())
                .lastFourDigits(request.getLastFour())
                .type("CARD")
                .build();
        return toResponse(paymentMethodRepository.save(method));
    }

    @Override
    @Transactional
    public void deletePaymentMethod(UUID userId, UUID methodId) {
        PaymentMethod existing = paymentMethodRepository.findByIdAndUserId(methodId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment method not found"));
        paymentMethodRepository.deleteById(existing.getId());
    }

    private PaymentMethodResponse toResponse(PaymentMethod method) {
        return PaymentMethodResponse.builder()
                .id(method.getId())
                .lastFour(method.getLastFourDigits())
                .build();
    }
}
