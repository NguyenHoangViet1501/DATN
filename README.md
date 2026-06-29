# CostMatch — Accounting / Reconciliation Tool

Công cụ **đối soát doanh thu / giá vốn / phí ship** cho BurgerPrints. Monorepo gồm backend (Spring Boot) và frontend (Next.js), tuân theo **LeadsGen Engineering Handbook v1.4**.

## Cấu trúc repo

```
accounting_bgp/
├── BE/accounting/      # Backend — Spring Boot 3.4.5 + Java 21 (xem BE/accounting/README.md)
└── FE/accounting/      # Frontend — Next.js + TypeScript (xem FE/accounting/README.md)
```

## Tech stack tóm tắt

| Tầng | Công nghệ |
|---|---|
| Backend | Java 21, Spring Boot 3.4.5, MySQL 8, JPA/Hibernate, Flyway, Redis (để sau), Resilience4j |
| Frontend | TypeScript (strict), Next.js 16 + React 19, TanStack Query, Zustand, React Hook Form + Zod, Tailwind CSS |
| Build/Test | Maven, JUnit 5 + Testcontainers / npm, Vitest + Playwright |

## Chạy nhanh

| | Backend | Frontend |
|---|---|---|
| Thư mục | `BE/accounting` | `FE/accounting` |
| Chuẩn bị | JDK 21 + MySQL chạy | Node 20+ + `npm install` |
| Lệnh chạy | `./mvnw spring-boot:run` (port 8080) | `npm run dev` (port 3000) |

Chi tiết xem README trong từng thư mục.

## Quy ước phát triển (theo Handbook v1.4)

- **Git Flow**: `master` → `release/*` → `develop` → `feature/LG-xxxx-*`. Nhánh làm việc hiện tại: `vietnh`.
- **Conventional Commits**: `feat(scope): ...`, `fix:`, `chore:`... kèm `Refs: LG-xxxx`.
- **PR ≤ 400 dòng**, review ≥ 1 approve, CI pass toàn bộ.
- **Cấu trúc code: package-by-feature** (BE §1.5) / feature-based (FE §2.5).
- **KHÔNG commit secret** (`.env`) — chỉ commit `.env.example`.
