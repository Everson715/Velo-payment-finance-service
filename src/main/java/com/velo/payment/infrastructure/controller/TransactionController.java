package com.velo.payment.infrastructure.controller;

import com.velo.payment.application.dto.request.AuthorizeRequest;
import com.velo.payment.application.dto.request.CaptureRequest;
import com.velo.payment.application.dto.request.RefundRequest;
import com.velo.payment.application.dto.response.TransactionResponse;
import com.velo.payment.application.usecase.TransactionUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionUseCase transactionUseCase;

    private UUID getUserId() {
        String userIdStr = SecurityContextHolder.getContext().getAuthentication().getName();
        return UUID.fromString(userIdStr);
    }

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    @PostMapping("/authorize")
    public ResponseEntity<TransactionResponse> authorize(@Valid @RequestBody AuthorizeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionUseCase.authorize(getUserId(), request));
    }

    @PostMapping("/capture")
    public ResponseEntity<TransactionResponse> capture(
            @Valid @RequestBody CaptureRequest request,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey) {
        return ResponseEntity.ok(transactionUseCase.capture(getUserId(), request, idempotencyKey));
    }

    @PostMapping("/refund")
    public ResponseEntity<TransactionResponse> refund(@Valid @RequestBody RefundRequest request) {
        return ResponseEntity.ok(transactionUseCase.refund(getUserId(), isAdmin(), request));
    }

    @GetMapping("/history")
    public ResponseEntity<List<TransactionResponse>> getHistory() {
        return ResponseEntity.ok(transactionUseCase.getHistory(getUserId()));
    }

    @GetMapping("/receipt/{tripId}")
    public ResponseEntity<TransactionResponse> getReceipt(@PathVariable UUID tripId) {
        return ResponseEntity.ok(transactionUseCase.getReceipt(getUserId(), isAdmin(), tripId));
    }
}
