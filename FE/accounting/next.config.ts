import type { NextConfig } from "next";

// Dev proxy: trình duyệt gọi same-origin /api/* → Next rewrite sang backend (tránh CORS).
// Prod: đặt BACKEND_URL theo môi trường (hoặc thay bằng cấu hình CORS phía BE).
const backendUrl = process.env.BACKEND_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  async rewrites() {
    return [{ source: "/api/:path*", destination: `${backendUrl}/api/:path*` }];
  },
};

export default nextConfig;
