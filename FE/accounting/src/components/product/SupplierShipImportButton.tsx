"use client";

import { useState } from "react";
import { Upload } from "lucide-react";
import { useIsAdmin } from "@/stores/auth-store";
import { ImportSupplierShipDialog } from "@/components/product/ImportSupplierShipDialog";
import { Button } from "@/components/ui/Button";

/** Nút mở dialog import giá ship trả sup — state để ở đây để page chỉ còn layout (§2.7). */
export function SupplierShipImportButton() {
  // Import giá trả sup chỉ dành cho quản trị viên — BE chặn bằng @PreAuthorize. Kiểm tra ngay
  // trong component nút (thay vì ở trang) vì hai trang bao ngoài là server component, không dùng
  // được hook.
  const isAdmin = useIsAdmin();
  const [open, setOpen] = useState(false);

  // Early return đặt SAU mọi hook: React yêu cầu số lượng và thứ tự hook không đổi giữa các lần
  // render, thoát sớm trước useState sẽ làm hỏng quy tắc đó.
  if (!isAdmin) {
    return null;
  }

  return (
    <>
      <Button
        variant="primary"
        leftIcon={<Upload className="h-4 w-4" />}
        onClick={() => setOpen(true)}
      >
        Import giá ship sup
      </Button>

      {open ? <ImportSupplierShipDialog onClose={() => setOpen(false)} /> : null}
    </>
  );
}
