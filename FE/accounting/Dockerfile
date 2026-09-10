# syntax=docker/dockerfile:1
#
# Frontend accounting — Next.js 16 + React 19, chạy standalone server (next.config.ts:
# output: "standalone"). Build bằng `docker compose build fe` ở root repo.

# ---------- Stage 1: dependency ----------
FROM node:22-alpine AS deps
WORKDIR /app

# libc6-compat: binary native của SWC (compiler của Next) build cho glibc, Alpine dùng musl.
RUN apk add --no-cache libc6-compat

# HUSKY=0: package.json có script `prepare: husky`, npm ci sẽ chạy nó và husky không tìm thấy
# .git trong container → tắt hẳn, git hook không liên quan tới việc build image.
ENV HUSKY=0

COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci

# ---------- Stage 2: build ----------
FROM node:22-alpine AS build
WORKDIR /app
RUN apk add --no-cache libc6-compat
ENV HUSKY=0 NEXT_TELEMETRY_DISABLED=1

COPY --from=deps /app/node_modules ./node_modules
COPY . .

# Cả 2 biến này được "nướng" vào bundle/manifest lúc build, KHÔNG đọc lại lúc chạy:
#  - NEXT_PUBLIC_API_URL: vào bundle browser (src/lib/api/client.ts). Để RỖNG để apiFetch gọi
#    same-origin /api/... rồi đi qua rewrite → không cần CORS. Bỏ trống biến này thì client.ts
#    fallback sang http://localhost:8080 và trình duyệt của người dùng sẽ gọi vào máy họ.
#  - BACKEND_URL: đích của rewrites, vào routes-manifest.json. Mặc định trỏ service `be` trong
#    compose network.
ARG NEXT_PUBLIC_API_URL=""
ARG BACKEND_URL="http://be:8080"
ENV NEXT_PUBLIC_API_URL=$NEXT_PUBLIC_API_URL
ENV BACKEND_URL=$BACKEND_URL

RUN npm run build

# ---------- Stage 3: runtime ----------
FROM node:22-alpine AS runtime
WORKDIR /app
RUN apk add --no-cache libc6-compat
ENV NODE_ENV=production NEXT_TELEMETRY_DISABLED=1 PORT=3000 HOSTNAME=0.0.0.0

# Chạy bằng user thường (image node đã có sẵn user `node` uid 1000).
# standalone server KHÔNG tự bao gồm 2 thứ này, phải copy tay:
#   .next/static  → JS/CSS chunk
#   public        → asset tĩnh
COPY --from=build --chown=node:node /app/.next/standalone ./
COPY --from=build --chown=node:node /app/.next/static ./.next/static
COPY --from=build --chown=node:node /app/public ./public

USER node
EXPOSE 3000

# Next không có endpoint health riêng → dùng chính trang chủ, coi mọi status < 500 là "server
# còn sống". `/` trả 307 redirect sang /login; busybox wget KHÔNG follow 307 nên nó báo fail dù
# app hoàn toàn bình thường → dùng http của node (có sẵn trong image) thay vì wget.
HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=5 \
    CMD node -e "require('http').get({host:'127.0.0.1',port:3000,path:'/'},r=>process.exit(r.statusCode<500?0:1)).on('error',()=>process.exit(1))"

CMD ["node", "server.js"]
