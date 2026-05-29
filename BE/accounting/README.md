# CostMatch — Backend

Service backend của công cụ đối soát (đối soát doanh thu / giá vốn / phí ship). Theo **Handbook v1.4 — Phần 1 (Backend)**.

## Tech stack

| Lớp | Công nghệ |
|---|---|
| Ngôn ngữ | **Java 21** (LTS) |
| Framework | **Spring Boot 3.4.5** |
| Build | Maven (dùng `./mvnw`) |
| DB | **MySQL 8** + JPA/Hibernate + **Flyway** (migration) |
| Cache/Queue | Redis 7 (Lettuce) — *tạm tắt, bật khi cần* |
| Resilience | Resilience4j (retry + circuit breaker) |
| Quan sát | Actuator + Micrometer/Prometheus, JSON log (logback + logstash encoder) |
| Test | JUnit 5, Mockito, AssertJ, **Testcontainers** (MySQL/Redis) |

## Yêu cầu môi trường

- **JDK 21** (vd `/usr/lib/jvm/java-21-openjdk-amd64`). IntelliJ: set Project SDK = 21.
- **MySQL 8** đang chạy ở `localhost:3306`.
- (Tùy chọn) **Docker** — chỉ cần khi chạy integration test (Testcontainers).

## Cấu hình

Tạo file `.env` từ mẫu (KHÔNG commit `.env` — §0.3):

```bash
cp .env.example .env
```

`.env` (mặc định cho local):

```
DB_HOST=localhost
DB_PORT=3306
DB_NAME=accounting
DB_USER=root
DB_PASSWORD=root
```

Schema `accounting` tự tạo khi khởi động (`createDatabaseIfNotExist=true`); Flyway tự tạo bảng.

## Chạy

```bash
./mvnw spring-boot:run          # chạy app (http://localhost:8080)
./mvnw clean compile            # build
./mvnw test                     # unit test
./mvnw verify                   # full: test + coverage + spotbugs (CẦN Docker cho Testcontainers)
./mvnw spotless:apply           # format code (Google Java Format)
```

### Tooling (Handbook §1.3 — quality gate)

| Tool | Chạy khi |
|---|---|
| Spotless (Google Java Format) | `validate` / `spotless:apply` |
| Checkstyle, SpotBugs+findsecbugs, PMD | `validate` / `verify` |
| JaCoCo (coverage ≥ 70%) | `verify` |
| Error Prone | `./mvnw -Perrorprone compile` |
| OWASP Dependency-Check | `./mvnw -Psecurity verify` |

## Cấu trúc code — package-by-feature (§1.5)

```
com.leadsgen.accounting/
├── config/        # cross-cutting config
├── shared/        # ApiResponse, GlobalExceptionHandler, ErrorCode, util
└── <feature>/     # vd product/, import/, revenue/ — mỗi feature đủ controller/service/repository/domain/dto/mapper
```

## Quy ước (tóm tắt Handbook Phần 1)

- Controller **THIN**, Service **FAT** (`@Transactional` ở Service), Repository **DUMB**.
- DI **chỉ constructor** (`@RequiredArgsConstructor`), KHÔNG field injection.
- Tiền tệ `BigDecimal`, thời gian `Instant`/UTC, ID `UUID`; JSON wire `snake_case`.
- Query có timeout, chống N+1 (JOIN FETCH/`@EntityGraph`), pagination bắt buộc.
- External call: timeout + retry + circuit breaker; KHÔNG gọi external trong `@Transactional`.

Chi tiết: `codingrequirements_and_systemdesign/CODING_REQUIREMENTS_HANDBOOK.md` (nội bộ).
