# 재사용 패턴 실습 결과 (Ch.8 - 4가지 패턴)

> Software Architecture: The Hard Parts - 8장 재사용 패턴을 직접 구현하며 Trade-off를 체험한 기록

## 환경

- Java 17 (Amazon Corretto)
- Gradle 8.10.2 (wrapper)
- Spring Boot 3.2.5
- Docker + Docker Compose (Step 4)
- Envoy Proxy v1.30 (Step 4)

## 프로젝트 구조

```
├── step1-code-replication/     # 1단계: 코드 복제
│   ├── order-service/
│   └── payment-service/
├── step2-shared-library/       # 2단계: 공유 라이브러리
│   ├── common-lib/
│   ├── order-service/
│   └── payment-service/
├── step3-shared-service/       # 3단계: 공유 서비스
│   ├── discount-service/
│   ├── order-service/
│   └── payment-service/
└── step4-sidecar/              # 4단계: 사이드카 패턴
    ├── docker-compose.yml
    ├── envoy/
    ├── order-service/
    └── payment-service/
```

---

## Step 1: 코드 복제 (Code Replication)

### 개념
동일한 유틸리티 코드를 각 서비스에 복사해서 사용하는 가장 단순한 방식.

### 핵심 코드
양쪽 서비스에 **동일한 LoggingUtil**이 각각 존재:
- `order-service/src/.../util/LoggingUtil.java`
- `payment-service/src/.../util/LoggingUtil.java`

```java
// 두 서비스에 똑같은 코드가 복사되어 있음
public static void log(String method, String uri) {
    String timestamp = LocalDateTime.now().format(FORMATTER);
    System.out.printf("[%s] %s %s%n", timestamp, method, uri);
}
```

### 실행 방법

```bash
# 터미널 1
cd step1-code-replication/order-service
./gradlew bootRun

# 터미널 2
cd step1-code-replication/payment-service
./gradlew bootRun
```

### 테스트

```bash
# 주문 생성
curl -X POST localhost:8081/orders \
  -H "Content-Type: application/json" \
  -d '{"item":"book","quantity":2,"amount":25000}'

# 결제 생성
curl -X POST localhost:8082/payments \
  -H "Content-Type: application/json" \
  -d '{"orderId":1,"amount":25000}'

# 주문 목록 조회
curl localhost:8081/orders

# 결제 목록 조회
curl localhost:8082/payments
```

### 체험 포인트: 동기화 문제

order-service의 LoggingUtil에 duration 파라미터를 추가해봤다:

```java
// order-service만 수정됨 (v2)
public static void log(String method, String uri, long durationMs) {
    System.out.printf("[%s] %s %s (took %dms)%n", timestamp, method, uri, durationMs);
}

// payment-service는 그대로 (v1)
public static void log(String method, String uri) {
    System.out.printf("[%s] %s %s%n", timestamp, method, uri);
}
```

**결과**: 한쪽만 수정하면 로그 포맷이 달라짐. 서비스가 많아질수록 동기화가 불가능해짐.

### Trade-off
| 장점 | 단점 |
|------|------|
| 구현이 가장 간단 | 변경 시 모든 서비스를 일일이 수정해야 함 |
| 서비스 간 의존성 없음 | 누락 시 불일치 발생 |
| 배포 독립적 | 서비스가 늘어날수록 유지보수 지옥 |

---

## Step 2: 공유 라이브러리 (Shared Library)

### 개념
공통 코드를 별도 라이브러리(모듈)로 추출하고, 각 서비스가 의존성으로 가져다 쓰는 방식.

### 핵심 변화
```
Step 1: import com.example.order.util.LoggingUtil    (각자 복사본)
Step 2: import com.example.common.LoggingUtil         (공유 라이브러리)
```

Gradle 멀티 모듈 프로젝트:
```groovy
// order-service/build.gradle
dependencies {
    implementation project(':common-lib')  // ← 공유 라이브러리 참조
}
```

### 실행 방법

```bash
cd step2-shared-library

# 터미널 1: order-service
./gradlew :order-service:bootRun

# 터미널 2: payment-service
./gradlew :payment-service:bootRun
```

### 테스트

```bash
# 주문 생성
curl -X POST localhost:8081/orders \
  -H "Content-Type: application/json" \
  -d '{"item":"laptop","quantity":1,"amount":1500000}'

# 결제 생성
curl -X POST localhost:8082/payments \
  -H "Content-Type: application/json" \
  -d '{"orderId":1,"amount":1500000}'
```

### 체험 포인트: 버전 독립성

common-lib의 LoggingUtil을 수정해도 **재빌드 전까지는 기존 버전으로 동작**:

```java
// common-lib/LoggingUtil.java를 v2.0.0으로 수정
public static void log(String method, String uri) {
    System.out.printf("[%s] %s %s [common-lib v2.0.0]%n", ...);
}
```

- order-service만 재빌드 → v2.0.0 적용
- payment-service는 재빌드 안 함 → v1.0.0 유지
- **양쪽 다 정상 동작하지만 로그 포맷은 다름**

### Trade-off
| 장점 | 단점 |
|------|------|
| 수정 지점이 1곳 | 반영하려면 서비스를 재빌드+재배포 해야 함 |
| 각 서비스가 버전을 선택 가능 | 버전 불일치 시 일관성 깨질 수 있음 |
| 컴파일 타임 의존성 (런타임 안전) | 서비스가 많으면 배포 부담 커짐 |

---

## Step 3: 공유 서비스 (Shared Service)

### 개념
공통 로직을 독립된 마이크로서비스로 분리하고, 다른 서비스들이 REST API로 호출하는 방식.

### 핵심 구조

```
discount-service (8083)  ← 할인 계산 API
    ↑ REST 호출         ↑ REST 호출
order-service (8081)    payment-service (8082)
```

```java
// OrderController.java - discount-service를 REST로 호출
Map result = restTemplate.getForObject(
    discountServiceUrl + "/discounts?amount=" + request.getAmount(), Map.class);
double finalAmount = ((Number) result.get("finalAmount")).doubleValue();
```

### 실행 방법

```bash
cd step3-shared-service

# jar 빌드
./gradlew bootJar

# 세 서비스 각각 실행 (별도 터미널 또는 백그라운드)
java -jar discount-service/build/libs/discount-service-1.0.0.jar &
java -jar order-service/build/libs/order-service-1.0.0.jar &
java -jar payment-service/build/libs/payment-service-1.0.0.jar &
```

### 테스트: 정상 동작

```bash
# 할인 계산 직접 호출
curl "localhost:8083/discounts?amount=100000"
# → {"originalAmount":100000,"discountRate":0.1,"finalAmount":90000.0}

# 주문 생성 (할인 자동 적용)
curl -X POST localhost:8081/orders \
  -H "Content-Type: application/json" \
  -d '{"item":"keyboard","quantity":1,"amount":100000}'
# → {"amount":100000.0, "discountedAmount":90000.0}  ← 10% 할인!

# 결제도 동일하게 할인 적용
curl -X POST localhost:8082/payments \
  -H "Content-Type: application/json" \
  -d '{"orderId":1,"amount":100000}'
# → {"amount":100000.0, "discountedAmount":90000.0}
```

### 체험 포인트: SPOF (Single Point of Failure)

```bash
# discount-service 강제 종료!
kill -9 $(lsof -ti:8083)

# 주문 생성 시도
curl -X POST localhost:8081/orders \
  -H "Content-Type: application/json" \
  -d '{"item":"mouse","quantity":1,"amount":50000}'
# → Connection refused 또는 500 Internal Server Error
```

**결과**:
- `discount-service` 종료 → order-service, payment-service **둘 다 장애**
- 서비스 자체는 살아있는데 의존하는 서비스가 죽어서 연쇄 실패
- 이것이 **단일 장애점(SPOF)**

### Trade-off
| 장점 | 단점 |
|------|------|
| 변경 즉시 반영 (재빌드 불필요) | 런타임 의존성 → SPOF 위험 |
| 로직 중앙 집중 관리 | 네트워크 레이턴시 추가 |
| 언어/기술 독립적 | 장애 전파 (Cascading Failure) |

---

## Step 4: 사이드카 패턴 (Sidecar with Envoy)

### 개념
비즈니스 앱 컨테이너 옆에 운영 관심사(로깅, 라우팅 등)를 전담하는 프록시 컨테이너를 나란히 배치하는 방식.

### 핵심 구조

```
[외부] → :9091 (Envoy) → :8081 (order-service)     로그 O
[외부] → :9092 (Envoy) → :8082 (payment-service)   로그 O
[외부] → :8081 (직접)                               로그 X
```

```yaml
# docker-compose.yml 구성
services:
  order-service:     # 앱 컨테이너
  order-envoy:       # 사이드카 (Envoy 프록시)
  payment-service:   # 앱 컨테이너
  payment-envoy:     # 사이드카 (Envoy 프록시)
```

Envoy 로그 포맷:
```yaml
# envoy-order.yaml
text_format: "[ENVOY-ORDER] %START_TIME% %REQ(:METHOD)% %REQ(:PATH)% %RESPONSE_CODE% %DURATION%ms\n"
```

### 실행 방법

```bash
cd step4-sidecar

# jar 빌드
cd order-service && ./gradlew bootJar && cd ..
cd payment-service && ./gradlew bootJar && cd ..

# Docker Compose 실행
docker compose up --build -d

# 컨테이너 상태 확인
docker compose ps
```

### 테스트: Envoy 경유 vs 직접 요청

```bash
# 1) Envoy(9091)를 통한 요청 → 로그 남음
curl -X POST localhost:9091/orders \
  -H "Content-Type: application/json" \
  -d '{"item":"monitor","quantity":1,"amount":500000}'

# 2) 앱 직접(8081) 요청 → Envoy 로그 안 남음
curl -X POST localhost:8081/orders \
  -H "Content-Type: application/json" \
  -d '{"item":"mouse","quantity":2,"amount":30000}'

# Envoy 로그 확인
docker logs step4-sidecar-order-envoy-1 2>&1 | grep "ENVOY-ORDER"
# → [ENVOY-ORDER] 2026-02-20T12:46:52.198Z POST /orders 200 80ms
#    ↑ 9091 요청만 기록됨. 8081 직접 요청은 안 남음.

# payment도 동일
curl -X POST localhost:9092/payments \
  -H "Content-Type: application/json" \
  -d '{"orderId":1,"amount":500000}'

docker logs step4-sidecar-payment-envoy-1 2>&1 | grep "ENVOY-PAYMENT"
# → [ENVOY-PAYMENT] 2026-02-20T12:47:12.101Z POST /payments 200 82ms
```

### 정리

```bash
docker compose down
```

### 체험 포인트

**앱 코드를 한 줄도 수정하지 않았는데:**
- HTTP 메서드, 경로, 상태코드, 처리시간이 자동으로 로깅됨
- 비즈니스 로직과 운영 관심사(Operational Concern)가 완전 분리됨
- 실제 서비스 메시(Istio)가 바로 이 원리로 동작함

### Trade-off
| 장점 | 단점 |
|------|------|
| 앱 코드 무변경 | 컨테이너 수 2배 (앱 + 사이드카) |
| 운영 관심사 완전 분리 | 운영/디버깅 복잡도 증가 |
| 언어 무관 (어떤 앱이든 적용) | 네트워크 홉 추가 |

---

## 전체 비교 요약

| 패턴 | 공유 방식 | 변경 반영 | 런타임 의존 | SPOF | 복잡도 |
|------|----------|----------|-----------|------|-------|
| 코드 복제 | 파일 복사 | 각각 수동 수정 | 없음 | 없음 | 낮음 |
| 공유 라이브러리 | jar/모듈 의존 | 재빌드 필요 | 없음 | 없음 | 중간 |
| 공유 서비스 | REST API 호출 | 즉시 반영 | **있음** | **있음** | 중간 |
| 사이드카 | 프록시 컨테이너 | 사이드카만 재배포 | 있음 | 사이드카 한정 | 높음 |

### 핵심 교훈

> **은탄환은 없다 (No Silver Bullet)**
>
> 각 패턴은 하나의 문제를 해결하면서 다른 문제를 만들어낸다.
> 상황에 맞는 패턴을 고르는 것이 아키텍트의 역할이다.

---

## 포트 정리

| 서비스 | 포트 | Envoy 포트 (Step 4) |
|--------|------|---------------------|
| order-service | 8081 | 9091 |
| payment-service | 8082 | 9092 |
| discount-service | 8083 | - |
| Envoy Admin (order) | - | 9901 |
| Envoy Admin (payment) | - | 9902 |
