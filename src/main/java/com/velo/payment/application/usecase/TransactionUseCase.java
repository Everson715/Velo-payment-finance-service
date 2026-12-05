package com.velo.payment.application.usecase;

import com.velo.payment.application.dto.request.AuthorizeRequest;
import com.velo.payment.application.dto.request.CaptureRequest;
import com.velo.payment.application.dto.request.RefundRequest;
import com.velo.payment.application.dto.response.TransactionResponse;

import java.util.List;
import java.util.UUID;

public interface TransactionUseCase {
    TransactionResponse authorize(UUID passengerId, AuthorizeRequest request);
    TransactionResponse capture(UUID callerId, CaptureRequest request, String idempotencyKey);
    TransactionResponse refund(UUID callerId, boolean isAdmin, RefundRequest request);
    List<TransactionResponse> getHistory(UUID userId);
    TransactionResponse getReceipt(UUID userId, boolean isAdmin, UUID tripId);
}
