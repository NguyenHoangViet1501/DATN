# CostMatch — Frontend

Giao diện công cụ đối soát. Theo **Handbook v1.4 — Phần 2 (Frontend)**.

## Tech stack

| Lớp | Công nghệ |
|---|---|
| Ngôn ngữ | **TypeScript** (strict mode đầy đủ — §2.4) |
| Framework | **Next.js 16** (App Router) + **React 19** |
| Server state | **TanStack Query** (KHÔNG fetch bằng `useEffect`) |
| Client state | **Zustand** |
| Form | **React Hook Form + Zod** |
| Styling | **Tailwind CSS** |
| Test | **Vitest** + Testing Library, **Playwright** (E2E) |
| Chất lượng | ESLint (cấm `any`/`!`), Prettier, size-limit (≤ 250KB) |

## Yêu cầu môi trường

- **Node 20+** (đang dùng Node 24) + **npm**.

## Cấu hình

```bash
npm install
cp .env.example .env.local       # KHÔNG commit .env.local (§2.15)
```

`.env.local`:

```
NEXT_PUBLIC_API_URL=http://localhost:8080   # URL backend
```

## Scripts

```bash
npm run dev          # dev server (http://localhost:3000)
npm run build        # production build
npm run lint         # ESLint
npm run typecheck    # tsc --noEmit (strict)
npm test             # Vitest (unit)
npm run test:e2e     # Playwright (cần: npx playwright install)
npm run format       # Prettier
npm run size         # size-limit (sau khi build)
```

## Cấu trúc — feature-based (§2.5)

```
src/
├── app/                  # Next.js App Router (routes)
│   ├── layout.tsx        # wrap <Providers>
│   └── providers.tsx     # TanStack Query provider
├── features/<feature>/   # vd product/ — { api, hooks, schemas }
│   └── product/
│       ├── api/          # gọi BE qua lib/api client
│       ├── hooks/        # useQuery / useMutation
│       └── schemas/      # Zod schema (validate + snake→camel)
├── lib/api/              # client.ts (fetch wrapper + Zod + timeout), query-client.ts
├── stores/               # Zustand (global client state)
└── components/ui/        # UI dùng chung (shadcn/ui)
```

## Quy ước (tóm tắt Handbook Phần 2)

- Function component only; hook prefix `use`; key list dùng id (không index).
- 3 loại state → 3 tool: local (`useState`) / server (TanStack Query) / global (Zustand).
- Gọi API qua `lib/api/client.ts` tập trung, validate response bằng Zod; retry 5xx, KHÔNG retry 4xx.
- `any` và non-null `!` BỊ CẤM (trừ test). Component < 200 dòng.

Chi tiết: `codingrequirements_and_systemdesign/CODING_REQUIREMENTS_HANDBOOK.md` (nội bộ).
