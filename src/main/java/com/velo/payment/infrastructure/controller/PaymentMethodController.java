package com.velo.payment.infrastructure.controller;

import com.velo.payment.application.dto.request.CreatePaymentMethodRequest;
import com.velo.payment.application.dto.response.PaymentMethodResponse;
import com.velo.payment.application.usecase.PaymentMethodUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments/methods")
@RequiredArgsConstructor
public class PaymentMethodController {

    private final PaymentMethodUseCase paymentMethodUseCase;

    private UUID getUserId() {
        String userIdStr = SecurityContextHolder.getContext().getAuthentication().getName();
        return UUID.fromString(userIdStr);
    }

    @GetMapping
    public ResponseEntity<List<PaymentMethodResponse>> getMethods() {
        return ResponseEntity.ok(paymentMethodUseCase.getPaymentMethods(getUserId()));
    }

    @PostMapping
    public ResponseEntity<PaymentMethodResponse> addMethod(@Valid @RequestBody CreatePaymentMethodRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(paymentMethodUseCase.addPaymentMethod(getUserId(), request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMethod(@PathVariable UUID id) {
        paymentMethodUseCase.deletePaymentMethod(getUserId(), id);
        return ResponseEntity.noContent().build();
    }
}
