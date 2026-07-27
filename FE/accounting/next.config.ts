import type { NextConfig } from "next";

// Dev proxy: trình duyệt gọi same-origin /api/* → Next rewrite sang backend (tránh CORS).
// Prod: đặt BACKEND_URL theo môi trường (hoặc thay bằng cấu hình CORS phía BE).
const backendUrl = process.env.BACKEND_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  async rewrites() {
    return [{ source: "/api/:path*", destination: `${backendUrl}/api/:path*` }];
  },
  // Next mặc định chặn body > 10MB khi đi qua proxy (rewrites) → upload Sale report/xưởng lớn bị
  // đứt sau 30s, BE thấy ClientAbortException. Nới theo giới hạn của BE (multipart 25MB).
  experimental: { proxyClientMaxBodySize: "25mb" },
};

export default nextConfig;
