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
| Backend | Java 21, Spring Boot 3.4.5, MySQL 8, JPA/Hibernate, Flyway, Redis, Spring Security (JWT), Resilience4j |
| Frontend | TypeScript (strict), Next.js 16 + React 19, TanStack Query, Zustand, React Hook Form + Zod, Tailwind CSS |
| Build/Test | Maven, JUnit 5 + Testcontainers / npm, Vitest + Playwright |

## Chạy nhanh

| | Backend | Frontend |
|---|---|---|
| Thư mục | `BE/accounting` | `FE/accounting` |
| Chuẩn bị | JDK 21 + MySQL + Redis chạy, `JWT_SECRET` trong `.env` | Node 20+ + `npm install` |
| Lệnh chạy | `./mvnw spring-boot:run` (port 8080) | `npm run dev` (port 3000) |

Chi tiết xem README trong từng thư mục.

## Chạy bằng Docker

Một stack duy nhất (MySQL + BE + FE) dùng chung cho **local** và **server** — khác biệt giữa hai
môi trường nằm hết trong file `.env` ở root. Chỉ cần Docker, không cần cài JDK/Node/MySQL.

```bash
cp .env.docker.example .env     # sửa MYSQL_ROOT_PASSWORD, DB_PASSWORD, JWT_SECRET, ADMIN_*
./deploy.sh up                  # build image + khởi động
./deploy.sh import-db           # import doc/accounting_data.sql (~2.7 GB, 20-60 phút)
```

Xong thì mở <http://localhost:3000>. BE cần khoảng 1 phút để Flyway validate migration —
theo dõi bằng `./deploy.sh logs be`.

| Lệnh | Việc |
|---|---|
| `./deploy.sh up` | Build image còn thiếu + khởi động |
| `./deploy.sh rebuild` | Build lại toàn bộ từ code hiện tại rồi thay container — **lệnh CI gọi trên server** |
| `./deploy.sh down` | Dừng stack, **giữ** dữ liệu DB |
| `./deploy.sh destroy` | Dừng + **xoá** volume DB (hỏi xác nhận) |
| `./deploy.sh logs [mysql\|be\|fe]` | Log realtime |
| `./deploy.sh mysql` | Mở mysql client trong container |
| `./deploy.sh import-db [file]` | Import dump (file phải nằm trong `doc/`) |

### Port

| Service | Port host | Ghi chú |
|---|---|---|
| FE | 3000 | Cửa duy nhất mở ra ngoài (`FE_BIND=0.0.0.0`) |
| Redis | *không publish* | Chỉ dùng trong network nội bộ |
| BE | 8080 | Bind `127.0.0.1` — FE gọi BE qua network nội bộ, port này chỉ để debug |
| MySQL | **13306** | Không phải 3306, để không tranh port với MySQL cài native trên máy dev |

Muốn BE chạy native mà dùng DB trong Docker: sửa `BE/accounting/.env` → `DB_PORT=13306`.

### Deploy lên server

`.gitlab-ci.yml` đã ssh vào server, `git pull` rồi gọi `./deploy.sh rebuild`. Lần đầu trên server
cần làm thêm 2 việc thủ công:

1. `cp .env.docker.example .env` và điền mật khẩu thật.
2. `scp` file `accounting_data.sql` vào `doc/` rồi `./deploy.sh import-db` — thư mục `doc/`
   nằm trong `.gitignore` nên `git pull` **không** mang theo file dump.

### Ghi chú kỹ thuật

- **Không** dùng `/docker-entrypoint-initdb.d` cho dump: file 2.7 GB làm lần khởi động đầu treo
  im lặng hàng chục phút và fail giữa đường thì phải xoá volume làm lại. `import-db` chạy tách
  riêng, có tiến độ, chạy lại được, và tự dừng BE trong lúc import để Flyway không đụng vào bảng
  đang bị dump `DROP`/`CREATE`.
- `BACKEND_URL` và `NEXT_PUBLIC_API_URL` của FE bị Next **đóng băng lúc `next build`**, nên chúng
  là build arg trong `docker-compose.yml`, không phải env runtime.
- Image build **không** chạy quality gate (spotless/checkstyle/spotbugs/pmd/jacoco) — gate thuộc
  CI và `./mvnw verify` ở máy dev, không phải điều kiện để deploy chạy được.
- Redis là service **bắt buộc** kể từ khi có JWT — xem §Xác thực & Phân quyền bên dưới.

## Xác thực & Phân quyền

JWT + refresh token (SYSTEM_DESIGN §17).

### Vai trò

Hai mức:

| Vai trò | Được làm gì |
|---|---|
| `USER` | **Kế toán viên** — nhân viên nghiệp vụ: danh mục, import, đối soát. Toàn bộ chức năng trừ quản lý tài khoản |
| `ADMIN` | Mọi quyền của `USER` + **quản lý tài khoản người dùng** (xem danh sách, tạo, đổi mật khẩu, xoá) |

Lưu ở bảng `roles` + bảng nối `user_roles` (nhiều-nhiều) nên một người mang được nhiều vai trò —
`ADMIN` thực chất luôn kèm `USER`.

> **Lệch tài liệu:** `doc/use_case_spec.md` §1 vẫn mô tả **3** Actor (`User` / `Accountant` /
> `Admin`) và SYSTEM_DESIGN §17 ghi `ACCOUNTANT`/`OPS`/`ADMIN`. Mô hình 3 vai trò từng được cài ở
> `V117`, sau đó `V118` gộp `ACCOUNTANT` vào `USER` theo quyết định 2026-09-10. **Cần sửa lại tài
> liệu cho khớp code trước khi bảo vệ đồ án.**

### Phân quyền API

| Nhóm endpoint | Ai gọi được |
|---|---|
| `/api/v1/auth/login`, `/refresh`, `/logout` | public |
| `/api/v1/users/**` (quản lý tài khoản) | `ADMIN` |
| Mọi API còn lại | **chỉ cần đăng nhập** — chưa phân quyền theo vai trò |

Việc siết phân quyền cho từng API nghiệp vụ (ví dụ "chỉ ADMIN được xoá") **tạm hoãn** theo quyết
định 2026-09-10. Khi cần bật lại, thêm một dòng vào `auth/security/SecurityConfig.java`:

```java
.requestMatchers(HttpMethod.DELETE, "/api/**").hasRole("ADMIN")
```

đặt **ngay trước** dòng `.anyRequest()` — thứ tự khai báo quyết định luật nào thắng. Lưu ý 6
endpoint `POST .../revoke` (huỷ đợt import) là thao tác xoá nhưng **không** phải HTTP DELETE nên
luật theo method sẽ không bắt được chúng.

### API xác thực

| Endpoint | Ghi chú |
|---|---|
| `POST /api/v1/auth/login` | Trả `access_token` + `refresh_token` + `user` |
| `POST /api/v1/auth/refresh` | Đổi refresh token lấy cặp mới; token cũ **bị thu hồi ngay** |
| `POST /api/v1/auth/logout` | Public vì thường được gọi lúc access token đã hết hạn |
| `GET /api/v1/auth/me` | Thông tin cá nhân |
| `POST /api/v1/auth/change-password` | User lấy từ token; đổi xong **đá mọi phiên khác** |

**Không có endpoint tự đăng ký.** Tài khoản do quản trị viên tạo tại màn hình
*Quản lý tài khoản › Danh sách tài khoản* (`/dashboard/accounts/users`), gọi `POST /api/v1/users`.

### Quản lý tài khoản (màn hình của ADMIN)

`/dashboard/accounts/users` — xem danh sách, tìm theo tên/email, tạo, đổi mật khẩu, xoá. Mọi thao
tác đều bằng popup.

| API | Việc |
|---|---|
| `GET /api/v1/users?search=&page=&size=` | Danh sách + tìm kiếm (chạy ở server, có phân trang) |
| `POST /api/v1/users` | Tạo tài khoản (chọn vai trò) |
| `PUT /api/v1/users/{id}/password` | Đặt lại mật khẩu — **không cần mật khẩu cũ**, thu hồi mọi phiên của người đó |
| `DELETE /api/v1/users/{id}` | Xoá tài khoản |

Hai chốt an toàn ở BE, không chỉ ẩn nút trên giao diện: **không tự xoá chính mình** và **không xoá
`ADMIN` cuối cùng**.

### Tài khoản quản trị

Hệ thống giữ **đúng một** tài khoản `ADMIN`, do `BE/accounting/.../auth/AdminAccountInitializer.java`
bảo đảm mỗi lần khởi động:

1. Chưa có tài khoản `ADMIN_EMAIL` → tạo mới với mật khẩu `ADMIN_PASSWORD` và vai trò `ADMIN`.
2. Mọi tài khoản `ADMIN` khác → hạ xuống `USER` (vẫn dùng được toàn bộ nghiệp vụ, chỉ mất quyền
   quản lý tài khoản).

```bash
ADMIN_EMAIL=admin@costmatch.local
ADMIN_PASSWORD=...        # >= 8 ký tự, >= 1 chữ hoa, >= 1 ký tự đặc biệt
ADMIN_ENFORCE_SINGLE=true # false = cho phép nhiều ADMIN cùng tồn tại
```

Vài điểm về hành vi, cố ý thiết kế như vậy:

- **`ADMIN_PASSWORD` chỉ dùng lúc TẠO MỚI.** Đổi giá trị trong `.env` sau đó không có tác dụng —
  nếu đồng bộ lại mỗi lần khởi động thì mật khẩu người dùng vừa tự đổi sẽ bị ghi đè âm thầm.
  Quên mật khẩu admin: xoá dòng trong bảng `users` rồi khởi động lại BE.
- **Không tạo được admin thì KHÔNG hạ quyền ai.** Thiếu `ADMIN_PASSWORD` hoặc mật khẩu không đạt
  quy tắc → ghi log ERROR và dừng lại, giữ nguyên các admin cũ. Làm ngược thứ tự sẽ dẫn tới trạng
  thái không còn admin nào và không ai vào lại được.
- **Bỏ trống `ADMIN_EMAIL` = tắt hẳn cơ chế này** (không tạo, không hạ quyền ai).
- Admin duy nhất mà đang `LOCKED` sẽ được mở khoá — nếu không thì cả hệ thống không ai vào được.

### Cấp / đổi vai trò

Nâng một tài khoản lên `ADMIN` hoặc hạ xuống: dùng màn hình quản lý tài khoản, hoặc SQL nếu cần.
Lưu ý nếu `ADMIN_ENFORCE_SINGLE=true` thì việc cấp `ADMIN` bằng SQL sẽ **bị gỡ ở lần khởi động BE
kế tiếp** — muốn nhiều admin thì đặt `ADMIN_ENFORCE_SINGLE=false`.

Đổi vai trò chỉ có hiệu lực khi access token hiện tại hết hạn (≤15 phút) vì quyền nằm trong token.
Muốn ép ngay: `redis-cli DEL auth:refresh:user:<user_id>`.

### Vận hành

- `JWT_SECRET` trong `.env` — tối thiểu 32 ký tự, BE **không khởi động** nếu thiếu. Sinh mới:
  `openssl rand -base64 48`. Đổi khoá = mọi người phải đăng nhập lại.
- Redis là **bắt buộc**, giữ danh sách refresh token còn hiệu lực. Không có Redis thì đăng nhập lỗi.
  Volume `redis-data` bật `appendonly` — mất dữ liệu Redis đồng nghĩa đá tất cả người dùng ra ngoài.
- Access token 15 phút / refresh token 7 ngày (`JWT_ACCESS_TTL`, `JWT_REFRESH_TTL`).

## Quy ước phát triển (theo Handbook v1.4)

- **Git Flow**: `master` → `release/*` → `develop` → `feature/LG-xxxx-*`. Nhánh làm việc hiện tại: `vietnh`.
- **Conventional Commits**: `feat(scope): ...`, `fix:`, `chore:`... kèm `Refs: LG-xxxx`.
- **PR ≤ 400 dòng**, review ≥ 1 approve, CI pass toàn bộ.
- **Cấu trúc code: package-by-feature** (BE §1.5) / feature-based (FE §2.5).
- **KHÔNG commit secret** (`.env`) — chỉ commit `.env.example`.
