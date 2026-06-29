import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import type { ReactElement } from "react";
import { describe, expect, it, vi } from "vitest";
import { makeQueryClient } from "@/lib/api/query-client";
import LoginPage from "./page";

// next/navigation: stub useRouter (useLogin gọi tới).
vi.mock("next/navigation", () => ({
  useRouter: () => ({ replace: vi.fn(), push: vi.fn() }),
}));

function renderWithQuery(ui: ReactElement) {
  return render(<QueryClientProvider client={makeQueryClient()}>{ui}</QueryClientProvider>);
}

describe("LoginPage", () => {
  it("hiển thị field email + mật khẩu, nút bị mờ ban đầu", () => {
    renderWithQuery(<LoginPage />);
    expect(screen.getByLabelText("Email")).toBeInTheDocument();
    expect(screen.getByLabelText("Mật khẩu")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Đăng nhập" })).toBeDisabled();
  });

  it("blur ô rỗng → hiện lỗi 'bạn chưa nhập'", async () => {
    const user = userEvent.setup();
    renderWithQuery(<LoginPage />);
    await user.click(screen.getByLabelText("Email"));
    await user.tab(); // blur email → focus password
    expect(await screen.findByText("Bạn chưa nhập email")).toBeInTheDocument();
    await user.tab(); // blur password
    expect(await screen.findByText("Bạn chưa nhập mật khẩu")).toBeInTheDocument();
  });

  it("giữ nguyên giá trị email sau khi blur (không bị mất chữ)", async () => {
    const user = userEvent.setup();
    renderWithQuery(<LoginPage />);
    const email = screen.getByLabelText("Email") as HTMLInputElement;
    await user.type(email, "a@x.com");
    await user.tab(); // blur ra khỏi ô
    expect(email.value).toBe("a@x.com");
  });

  it("nhập đủ 2 trường → nút đăng nhập sáng (enabled)", async () => {
    const user = userEvent.setup();
    renderWithQuery(<LoginPage />);
    await user.type(screen.getByLabelText("Email"), "a@x.com");
    await user.type(screen.getByLabelText("Mật khẩu"), "whatever");
    await user.tab();
    await waitFor(() =>
      expect(screen.getByRole("button", { name: "Đăng nhập" })).toBeEnabled(),
    );
  });
});
