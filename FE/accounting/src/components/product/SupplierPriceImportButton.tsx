"use client";

import { useState } from "react";
import { Upload } from "lucide-react";
import { useIsAdmin } from "@/stores/auth-store";
import { ImportPriceSheetDialog } from "@/components/product/ImportPriceSheetDialog";
import { Button } from "@/components/ui/Button";

/**
 * Nút mở dialog import cho tab BẢNG GIÁ TRẢ SUP — chọn sẵn loại giá {@code SUPPLIER}.
 *
 * <p>Tách khỏi page vì page (App Router) chỉ được chứa layout + composition, không giữ state
 * nghiệp vụ (handbook §2.7). Dialog vẫn cho đổi loại giá nếu chọn nhầm tab.
 */
export function SupplierPriceImportButton() {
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
        Import giá trả sup
      </Button>

      <ImportPriceSheetDialog open={open} onClose={() => setOpen(false)} defaultSource="SUPPLIER" />
    </>
  );
}
