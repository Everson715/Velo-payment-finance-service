package com.velo.payment.application.usecase;

import com.velo.payment.application.dto.request.CreatePaymentMethodRequest;
import com.velo.payment.application.dto.response.PaymentMethodResponse;

import java.util.List;
import java.util.UUID;

public interface PaymentMethodUseCase {
    List<PaymentMethodResponse> getPaymentMethods(UUID userId);
    PaymentMethodResponse addPaymentMethod(UUID userId, CreatePaymentMethodRequest request);
    void deletePaymentMethod(UUID userId, UUID methodId);
}
