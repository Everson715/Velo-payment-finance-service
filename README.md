# VELO — Payment & Finance Service (`Velo-payment-finance-service`)

Microsserviço financeiro responsável por métodos de pagamento tokenizados, autorização e captura idempotente de corridas, carteira de motoristas e saques com trava pessimista no ecossistema **VELO**.

## Stack & Segurança
- **Linguagem / Framework:** Java 17 + Spring Boot 3.2.4 + Spring Security + Spring Data JPA + Spring Actuator
- **Banco de Dados:** PostgreSQL 15 dedicado (`velo_payments` — tabelas `transactions`, `payment_methods`, `wallets`)
- **Validação Síncrona de Tokens (Blacklist em tempo real):** `JwtUtil` + `JwtAuthenticationFilter` validam cada requisição contra o endpoint interno `GET /api/v1/auth/verify` do `identity-driver` na `internal-net`, garantindo bloqueio imediato (`401 Unauthorized`) de tokens revogados; RBAC granular (`SecurityConfig`) retornando `403 Forbidden` em papel sem permissão
- **Idempotência & Concorrência:** Captura idempotente por `X-Idempotency-Key` / `tripId` (sem duplo crédito) e saque protegido por `LockModeType.PESSIMISTIC_WRITE` (`findByDriverIdWithPessimisticLock`)
- **Observabilidade:** Logs estruturados em **JSON** (`logback-spring.xml`) com `correlation_id` via `CorrelationIdFilter` e healthcheck em `/actuator/health`
- **Container:** Multi-stage build (`maven:3.9-eclipse-temurin-17-alpine` → `eclipse-temurin:17-jre-alpine`), execução non-root (`USER appuser`)

## Arquitetura em Camadas
- **Aplicação (`com.velo.payment.application`):** DTOs com Jakarta Validation (`@Valid`, `@NotNull`, `@DecimalMin`), interfaces de UseCase (`TransactionUseCase`, `WalletUseCase`, `PaymentMethodUseCase`) e implementações transacionais (`@Transactional`).
- **Domínio (`com.velo.payment.domain`):** Entidades puras (`Transaction`, `Wallet`, `PaymentMethod`), enums (`TransactionStatus`, `TransactionType`), exceções de negócio e interfaces de repositório.
- **Infraestrutura (`com.velo.payment.infrastructure`):** Controllers REST (`/api/v1/payments`), `SecurityConfig`, `JwtAuthenticationFilter`, `JwtUtil`, `CorrelationIdFilter`, `GlobalExceptionHandler` e adapters JPA.

## Principais Endpoints (via API Gateway `/api/v1`)

| Método | Rota | Papel (RBAC) | Descrição |
|---|---|---|---|
| `GET` | `/api/v1/payments/methods` | `PASSENGER`, `ADMIN` | Lista métodos de pagamento do usuário autenticado |
| `POST` | `/api/v1/payments/methods` | `PASSENGER`, `ADMIN` | Cadastra cartão tokenizado |
| `DELETE` | `/api/v1/payments/methods/{id}` | `PASSENGER` (dono) | Remove método de pagamento |
| `POST` | `/api/v1/payments/authorize` | `PASSENGER`, `ADMIN` | Pré-autoriza valor estimado da corrida (`AUTHORIZED`) |
| `POST` | `/api/v1/payments/capture` | `DRIVER`, `PASSENGER`, `ADMIN` | Captura idempotente (`X-Idempotency-Key`) e credita carteira do motorista |
| `POST` | `/api/v1/payments/refund` | Dono ou `ADMIN` | Estorna transação capturada (protegido contra IDOR) |
| `GET` | `/api/v1/payments/history` | Autenticado | Histórico de transações do usuário |
| `GET` | `/api/v1/payments/receipt/{tripId}` | Dono ou `ADMIN` | Recibo da viagem (protegido contra IDOR) |
| `GET` | `/api/v1/payments/balance` | `DRIVER` | Saldo disponível na carteira do motorista |
| `POST` | `/api/v1/payments/withdraw` | `DRIVER` | Saque com trava pessimista no PostgreSQL (`204 No Content`) |

## Testes Automatizados (JUnit 5 + Mockito)

```bash
mvn test
```
Inclui `TransactionUseCaseImplTest` (autorização, captura idempotente sem duplo crédito e bloqueio IDOR) e `WalletUseCaseImplTest` (saque com lock pessimista e saldo insuficiente).
