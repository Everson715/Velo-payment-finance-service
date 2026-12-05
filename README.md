# VELO — Payment & Finance Service (`Velo-payment-finance-service`)

Microsserviço financeiro de alta criticidade do ecossistema **VELO**, responsável por métodos de pagamento tokenizados, pré-autorização e captura idempotente de corridas, carteira de motoristas e saques com trava pessimista no banco de dados.

---

## Stack & Segurança
- **Linguagem / Framework:** Java 17 + Spring Boot 3.2.4 + Spring Security + Spring Data JPA + Spring Actuator
- **Banco de Dados:** PostgreSQL 15 dedicado (`velo_payments` — tabelas `transactions`, `payment_methods`, `wallets`)
- **Validação Síncrona de Tokens (Blacklist em tempo real):** `JwtAuthenticationFilter` + `JwtUtil` chamam `GET /api/v1/auth/verify` no `identity-driver` via `internal-net` a cada requisição financeira, garantindo rejeição imediata (`401 Unauthorized`) de tokens revogados
- **RBAC & IDOR:** `SecurityConfig` restringe `balance`/`withdraw` a `DRIVER` e `authorize`/`methods` a `PASSENGER`/`ADMIN` (`403 Forbidden`); `getReceipt` e `refund` validam propriedade (`AccessDeniedException` -> `403`)
- **Idempotência & Concorrência:** Captura idempotente por `X-Idempotency-Key` / `tripId` (previne duplo crédito) e saque com `LockModeType.PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`)
- **Observabilidade:** Logs estruturados em **JSON** (`logback-spring.xml`) com `correlation_id` (MDC via `CorrelationIdFilter`) e `/actuator/health`
- **Container:** Multi-stage build (`maven:3.9-eclipse-temurin-17-alpine` → `eclipse-temurin:17-jre-alpine`), execução non-root (`USER appuser`)

---

## Diagrama UML de Classes (Arquitetura Hexagonal / Camadas)

```mermaid
classDiagram
    class TransactionController {
        -TransactionUseCase transactionUseCase
        +authorize(AuthorizeRequest) ResponseEntity
        +capture(CaptureRequest, idempotencyKey) ResponseEntity
        +refund(RefundRequest) ResponseEntity
        +getHistory() ResponseEntity
        +getReceipt(UUID tripId) ResponseEntity
    }

    class WalletController {
        -WalletUseCase walletUseCase
        +getBalance() ResponseEntity
        +withdraw(WithdrawRequest) ResponseEntity
    }

    class PaymentMethodController {
        -PaymentMethodUseCase paymentMethodUseCase
        +getMethods() ResponseEntity
        +addMethod(CreatePaymentMethodRequest) ResponseEntity
        +deleteMethod(UUID id) ResponseEntity
    }

    class JwtAuthenticationFilter {
        -JwtUtil jwtUtil
        +doFilterInternal(req, res, chain) void
    }

    class JwtUtil {
        -String authVerifyUrl
        +verifyWithIam(String token) Optional~VerifiedUser~
    }

    class TransactionUseCase {
        <<interface>>
        +authorize(UUID, AuthorizeRequest) TransactionResponse
        +capture(UUID, CaptureRequest, String) TransactionResponse
        +refund(UUID, boolean, RefundRequest) TransactionResponse
        +getHistory(UUID) List~TransactionResponse~
        +getReceipt(UUID, boolean, UUID) TransactionResponse
    }

    class WalletUseCase {
        <<interface>>
        +getBalance(UUID) WalletBalanceResponse
        +withdraw(UUID, WithdrawRequest) void
        +credit(UUID, BigDecimal) void
    }

    class TransactionUseCaseImpl
    class WalletUseCaseImpl

    class TransactionRepository {
        <<interface>>
        +findByTripId(UUID) Optional~Transaction~
        +findByIdempotencyKey(String) Optional~Transaction~
        +save(Transaction) Transaction
    }

    class WalletRepository {
        <<interface>>
        +findByDriverId(UUID) Optional~Wallet~
        +findByDriverIdForUpdate(UUID) Optional~Wallet~
        +save(Wallet) Wallet
    }

    class Transaction {
        <<entity>>
        +UUID id
        +UUID tripId
        +BigDecimal amount
        +TransactionStatus status
        +String idempotencyKey
        +complete() void
    }

    class Wallet {
        <<entity>>
        +UUID id
        +UUID driverId
        +BigDecimal availableBalance
        +addBalance(BigDecimal) void
        +subtractBalance(BigDecimal) void
    }

    JwtAuthenticationFilter --> JwtUtil
    TransactionController --> TransactionUseCase
    WalletController --> WalletUseCase
    TransactionUseCaseImpl ..|> TransactionUseCase
    WalletUseCaseImpl ..|> WalletUseCase
    TransactionUseCaseImpl --> TransactionRepository
    TransactionUseCaseImpl --> WalletUseCase
    WalletUseCaseImpl --> WalletRepository
    TransactionRepository --> Transaction
    WalletRepository --> Wallet
```

---

## Estrutura de Diretórios

```text
Velo-payment-finance-service/
├── Dockerfile                          # Multi-stage Maven → Temurin 17 JRE non-root (USER appuser)
├── .dockerignore / pom.xml
└── src/
    ├── main/
    │   ├── resources/
    │   │   ├── application.yml         # Porta 8080, Postgres dedicado, AUTH_VERIFY_URL, Actuator
    │   │   └── logback-spring.xml      # Saída de logs estruturados em JSON com correlation_id
    │   └── java/com/velo/payment/
    │       ├── PaymentFinanceApplication.java
    │       ├── application/
    │       │   ├── dto/{request,response}/*.java
    │       │   └── usecase/{Transaction,Wallet,PaymentMethod}UseCase*.java
    │       ├── domain/
    │       │   ├── model/{Transaction,Wallet,PaymentMethod,enums/*}.java
    │       │   ├── repository/{Transaction,Wallet,PaymentMethod}Repository.java
    │       │   └── exception/*.java
    │       └── infrastructure/
    │           ├── config/{SecurityConfig,JwtAuthenticationFilter,JwtUtil,CorrelationIdFilter,GlobalExceptionHandler}.java
    │           ├── controller/{Transaction,Wallet,PaymentMethod}Controller.java
    │           └── persistence/{adapter,entity,mapper,repository}/*.java
    └── test/java/com/velo/payment/application/usecase/impl/
        ├── TransactionUseCaseImplTest.java
        └── WalletUseCaseImplTest.java
```

---

## Variáveis de Ambiente

| Variável | Padrão | Descrição |
|---|---|---|
| `SERVER_PORT` | `8080` | Porta HTTP interna |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | `velo-postgres-payments` / `5432` / `velo_payments` | Banco dedicado |
| `DB_USER` / `DB_PASSWORD` | `velo_payments_user` / `velo_payments_pass` | Credenciais do banco |
| `AUTH_VERIFY_URL` | `http://identity-driver:8000/api/v1/auth/verify` | Validação síncrona no IAM |

---

## Endpoints e Exemplos `curl` (via API Gateway)

| Método | Rota | Papel (RBAC) | Descrição |
|---|---|---|---|
| `GET` | `/api/v1/payments/methods` | `PASSENGER`, `ADMIN` | Lista cartões tokenizados do usuário |
| `POST` | `/api/v1/payments/methods` | `PASSENGER`, `ADMIN` | Cadastra novo método de pagamento |
| `DELETE` | `/api/v1/payments/methods/{id}` | `PASSENGER` (dono) | Remove método de pagamento |
| `POST` | `/api/v1/payments/authorize` | `PASSENGER`, `ADMIN` | Pré-autoriza corrida (`AUTHORIZED`) |
| `POST` | `/api/v1/payments/capture` | `DRIVER`, `PASSENGER`, `ADMIN` | Captura idempotente (`X-Idempotency-Key`) e credita motorista |
| `POST` | `/api/v1/payments/refund` | Dono ou `ADMIN` | Estorna transação capturada (protegido contra IDOR) |
| `GET` | `/api/v1/payments/history` | Autenticado | Histórico financeiro do usuário |
| `GET` | `/api/v1/payments/receipt/{tripId}` | Dono ou `ADMIN` | Recibo da viagem (protegido contra IDOR) |
| `GET` | `/api/v1/payments/balance` | `DRIVER` | Consulta saldo disponível |
| `POST` | `/api/v1/payments/withdraw` | `DRIVER` | Solicita saque com lock pessimista (`204`) |

```bash
# Cadastrar método de pagamento (PASSENGER)
curl -s -X POST http://localhost/api/v1/payments/methods \
  -H "Authorization: Bearer $PASSENGER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"gatewayToken":"tok_visa_4242","lastFour":"4242"}'

# Consultar saldo (DRIVER)
curl -s http://localhost/api/v1/payments/balance \
  -H "Authorization: Bearer $DRIVER_TOKEN"
```

---

## Execução e Testes

```bash
mvn test          # 2 suites / 5 testes JUnit 5 + Mockito
mvn clean package -DskipTests
```
