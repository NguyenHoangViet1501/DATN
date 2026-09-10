"use client";

import { QueryClientProvider } from "@tanstack/react-query";
import { useState, type ReactNode } from "react";
import { Toaster } from "@/components/ui/Toaster";
import { AuthBridge } from "@/features/auth/AuthBridge";
import { makeQueryClient } from "@/lib/api/query-client";

/**
 * Handbook §2.8/§2.9: TanStack Query cho server state.
 * QueryClient tạo 1 lần / mount (useState initializer) để tránh tạo lại mỗi render.
 */
export function Providers({ children }: { children: ReactNode }) {
  const [queryClient] = useState(makeQueryClient);

  return (
    <QueryClientProvider client={queryClient}>
      {/* Nối auth store vào API client (gắn Bearer token + tự refresh khi 401). */}
      <AuthBridge />
      {children}
      <Toaster />
    </QueryClientProvider>
  );
}
