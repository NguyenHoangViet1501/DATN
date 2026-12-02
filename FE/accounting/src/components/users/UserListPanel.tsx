"use client";

import { useEffect, useState } from "react";
import { KeyRound, Plus, Trash2 } from "lucide-react";
import { Badge, type BadgeVariant } from "@/components/ui/Badge";
import { Button } from "@/components/ui/Button";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { Pagination } from "@/components/ui/Pagination";
import { SearchBar } from "@/components/ui/SearchBar";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import type { AuthUser } from "@/features/auth/schemas/auth-schema";
import { useDeleteUser, useUsers } from "@/features/users/hooks/use-users";
import { useAuthStore } from "@/stores/auth-store";
import { CreateUserDialog } from "./CreateUserDialog";
import { ResetPasswordDialog } from "./ResetPasswordDialog";

/** 10 dòng/trang: bảng có nút thao tác trên mỗi dòng, dài quá phải cuộn mới thấy phân trang. */
const PAGE_SIZE = 10;

/** Nhãn + màu cho vai trò. ADMIN nổi bật để nhìn ra ngay ai có quyền cao nhất. */
const ROLE_LABELS: Record<string, { label: string; variant: BadgeVariant }> = {
  ADMIN: { label: "Quản trị viên", variant: "gold" },
  USER: { label: "Kế toán viên", variant: "info" },
};

/**
 * Danh sách tài khoản: tìm kiếm theo tên/email, tạo, đổi mật khẩu, xoá — tất cả bằng popup, không
 * chuyển trang.
 *
 * Tìm kiếm và phân trang chạy ở SERVER (BE nhận `search`/`page`/`size`), không lọc mảng ở client:
 * lọc phía client chỉ đúng trong phạm vi trang hiện tại, gõ tìm kiếm sẽ bỏ sót người ở trang sau.
 */
export function UserListPanel() {
  const currentUserId = useAuthStore((s) => s.user?.id);
  const [search, setSearch] = useState("");
  const [debouncedSearch, setDebouncedSearch] = useState("");
  const [page, setPage] = useState(0);
  const [createOpen, setCreateOpen] = useState(false);
  const [resetTarget, setResetTarget] = useState<AuthUser | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<AuthUser | null>(null);

  // Chờ người dùng ngừng gõ rồi mới gọi API — gõ 10 ký tự không nên thành 10 request.
  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedSearch(search);
      setPage(0);
    }, 300);
    return () => clearTimeout(timer);
  }, [search]);

  const query = useUsers({ search: debouncedSearch, page, size: PAGE_SIZE });
  const deleteUser = useDeleteUser();

  const users = query.data?.items ?? [];

  const confirmDelete = () => {
    if (!deleteTarget) {
      return;
    }
    deleteUser.mutate(deleteTarget.id, {
      onSuccess: () => {
        setDeleteTarget(null);
        // Xoá dòng duy nhất của trang → trang này không còn; lùi 1 trang thay vì hiện bảng trống.
        if (users.length === 1 && page > 0) {
          setPage(page - 1);
        }
      },
    });
  };

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <SearchBar
          value={search}
          onChange={setSearch}
          placeholder="Tìm theo tên hoặc email..."
          ariaLabel="Tìm kiếm tài khoản"
          className="sm:w-80"
        />
        <Button
          variant="primary"
          leftIcon={<Plus className="h-4 w-4" />}
          onClick={() => setCreateOpen(true)}
        >
          Tạo tài khoản
        </Button>
      </div>

      <div className="overflow-x-auto rounded-lg border border-zinc-200 bg-white">
        <table className="w-full min-w-[720px] text-sm">
          <thead className="bg-zinc-50 text-left text-xs uppercase tracking-wide text-zinc-500">
            <tr>
              <th className="px-4 py-3 font-semibold">Tên hiển thị</th>
              <th className="px-4 py-3 font-semibold">Email</th>
              <th className="px-4 py-3 font-semibold">Vai trò</th>
              <th className="px-4 py-3 font-semibold">Trạng thái</th>
              <th className="px-4 py-3 text-right font-semibold">Thao tác</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-zinc-100">
            {query.isPending ? (
              <StateRow>Đang tải...</StateRow>
            ) : query.isError ? (
              <StateRow>{authErrorMessage(query.error)}</StateRow>
            ) : users.length === 0 ? (
              <StateRow>
                {debouncedSearch
                  ? `Không tìm thấy tài khoản khớp "${debouncedSearch}"`
                  : "Chưa có tài khoản nào"}
              </StateRow>
            ) : (
              users.map((user) => {
                const isSelf = user.id === currentUserId;
                return (
                  <tr key={user.id} className="hover:bg-zinc-50/70">
                    <td className="px-4 py-3 font-medium text-brand-navy">
                      {user.displayName ?? "—"}
                      {isSelf ? <span className="ml-2 text-xs text-zinc-400">(bạn)</span> : null}
                    </td>
                    <td className="px-4 py-3 text-zinc-600">{user.email}</td>
                    <td className="px-4 py-3">
                      <div className="flex flex-wrap gap-1">
                        {user.roles.map((role) => {
                          const meta = ROLE_LABELS[role] ?? { label: role, variant: "neutral" };
                          return (
                            <Badge key={role} variant={meta.variant}>
                              {meta.label}
                            </Badge>
                          );
                        })}
                      </div>
                    </td>
                    <td className="px-4 py-3">
                      <Badge variant={user.status === "ACTIVE" ? "success" : "warning"}>
                        {user.status === "ACTIVE" ? "Đang hoạt động" : user.status}
                      </Badge>
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex justify-end gap-2">
                        <Button
                          variant="outline"
                          leftIcon={<KeyRound className="h-4 w-4" />}
                          onClick={() => setResetTarget(user)}
                        >
                          Đổi mật khẩu
                        </Button>
                        {/* Tự xoá mình sẽ tự khoá cửa — BE cũng chặn, ẩn nút để khỏi bấm nhầm. */}
                        <Button
                          variant="outline"
                          className="border-red-200 text-red-600 hover:bg-red-50"
                          leftIcon={<Trash2 className="h-4 w-4" />}
                          disabled={isSelf}
                          title={isSelf ? "Không thể xoá tài khoản đang đăng nhập" : undefined}
                          onClick={() => setDeleteTarget(user)}
                        >
                          Xoá
                        </Button>
                      </div>
                    </td>
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>

      {/* Luôn hiện (kể cả 1 trang) cho đồng bộ với các bảng khác trong hệ thống. */}
      {query.data ? (
        <Pagination
          page={page}
          totalPages={query.data.totalPages}
          totalElements={query.data.totalElements}
          itemLabel="tài khoản"
          onPageChange={setPage}
          disabled={query.isFetching}
        />
      ) : null}

      <CreateUserDialog open={createOpen} onClose={() => setCreateOpen(false)} />
      <ResetPasswordDialog user={resetTarget} onClose={() => setResetTarget(null)} />
      <ConfirmDialog
        open={deleteTarget !== null}
        danger
        title="Xoá tài khoản"
        message={
          <>
            Xoá tài khoản <strong>{deleteTarget?.email}</strong>? Thao tác này không hoàn tác được.
          </>
        }
        confirmLabel="Xoá"
        loading={deleteUser.isPending}
        onConfirm={confirmDelete}
        onCancel={() => setDeleteTarget(null)}
      />
    </div>
  );
}

function StateRow({ children }: { children: React.ReactNode }) {
  return (
    <tr>
      <td colSpan={5} className="px-4 py-10 text-center text-zinc-500">
        {children}
      </td>
    </tr>
  );
}
