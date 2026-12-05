package com.velo.payment.infrastructure.persistence.adapter;

import com.velo.payment.domain.model.PaymentMethod;
import com.velo.payment.domain.repository.PaymentMethodRepository;
import com.velo.payment.infrastructure.persistence.entity.PaymentMethodEntity;
import com.velo.payment.infrastructure.persistence.repository.SpringDataPaymentMethodRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class PaymentMethodRepositoryAdapter implements PaymentMethodRepository {

    private final SpringDataPaymentMethodRepository jpaRepository;

    public PaymentMethodRepositoryAdapter(SpringDataPaymentMethodRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public List<PaymentMethod> findByUserId(UUID userId) {
        return jpaRepository.findByUserId(userId).stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<PaymentMethod> findByIdAndUserId(UUID id, UUID userId) {
        return jpaRepository.findByIdAndUserId(id, userId).map(this::toDomain);
    }

    @Override
    public PaymentMethod save(PaymentMethod domain) {
        PaymentMethodEntity entity = PaymentMethodEntity.builder()
                .id(domain.getId())
                .userId(domain.getDriverId())
                .gatewayToken(domain.getToken())
                .lastFour(domain.getLastFourDigits())
                .build();
        return toDomain(jpaRepository.save(entity));
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
    }

    private PaymentMethod toDomain(PaymentMethodEntity entity) {
        return PaymentMethod.builder()
                .id(entity.getId())
                .driverId(entity.getUserId())
                .token(entity.getGatewayToken())
                .lastFourDigits(entity.getLastFour())
                .type("CARD")
                .build();
    }
}
