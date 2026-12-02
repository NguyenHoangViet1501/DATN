"use client";

import { useEffect, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { z } from "zod";
import { checkEmailAvailability } from "../api/users-api";

/** Chờ người dùng ngừng gõ rồi mới hỏi BE — gõ 20 ký tự không nên thành 20 request. */
const DEBOUNCE_MS = 400;

const emailFormat = z.email().max(255);

export type EmailAvailability = "idle" | "checking" | "available" | "taken" | "error";

/**
 * Kiểm tra email đã có tài khoản chưa NGAY khi đang gõ ở form tạo tài khoản.
 *
 * Chỉ hỏi BE khi email đúng định dạng (sai định dạng thì Zod của form đã báo). Trả "error" khi
 * không hỏi được — form vẫn cho tạo, BE sẽ chặn trùng lúc tạo.
 */
export function useEmailAvailability(email: string): EmailAvailability {
  const normalized = email.trim().toLowerCase();
  const [debounced, setDebounced] = useState(normalized);

  useEffect(() => {
    const timer = setTimeout(() => setDebounced(normalized), DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [normalized]);

  const isValidFormat = emailFormat.safeParse(debounced).success;
  const query = useQuery({
    queryKey: ["users", "email-availability", debounced],
    queryFn: () => checkEmailAvailability(debounced),
    enabled: isValidFormat,
    staleTime: 30_000,
    retry: false,
  });

  if (!emailFormat.safeParse(normalized).success) {
    return "idle";
  }
  // Còn đang gõ (chưa hết debounce) hoặc đang chờ BE trả lời.
  if (normalized !== debounced || query.isPending) {
    return "checking";
  }
  if (query.isError) {
    return "error";
  }
  return query.data ? "available" : "taken";
}
