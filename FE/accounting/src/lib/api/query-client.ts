import { QueryClient } from "@tanstack/react-query";
import { ApiError } from "./client";

/**
 * Handbook §2.9: retry tối đa 3 lần cho lỗi 5xx/network, KHÔNG retry 4xx.
 * staleTime mặc định 60s để tránh refetch thừa.
 */
export function makeQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: {
        staleTime: 60_000,
        retry: (failureCount, error) => {
          if (error instanceof ApiError && error.status >= 400 && error.status < 500) {
            return false;
          }
          return failureCount < 3;
        },
      },
      mutations: {
        retry: false,
      },
    },
  });
}
