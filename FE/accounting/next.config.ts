import type { NextConfig } from "next";

// Dev proxy: trình duyệt gọi same-origin /api/* → Next rewrite sang backend (tránh CORS).
// Prod: đặt BACKEND_URL theo môi trường (hoặc thay bằng cấu hình CORS phía BE).
// LƯU Ý khi chạy Docker: rewrites được Next "đóng băng" vào routes-manifest.json lúc `next build`,
// KHÔNG đọc lại env lúc chạy → BACKEND_URL phải truyền dạng build arg (xem FE/accounting/Dockerfile),
// đặt ở env runtime của container sẽ không có tác dụng.
const backendUrl = process.env.BACKEND_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  // Docker: gói server + đúng các dependency thực dùng vào .next/standalone (image ~200MB thay vì
  // kéo cả node_modules). Không ảnh hưởng `next dev`, chỉ đổi output của `next build`.
  output: "standalone",
  async rewrites() {
    return [{ source: "/api/:path*", destination: `${backendUrl}/api/:path*` }];
  },
  // Next mặc định chặn body > 10MB khi đi qua proxy (rewrites) → upload Sale report/xưởng lớn bị
  // đứt sau 30s, BE thấy ClientAbortException. Nới theo giới hạn của BE (multipart 25MB).
  experimental: { proxyClientMaxBodySize: "25mb" },
};

export default nextConfig;
