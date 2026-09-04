"use client";

import { useState } from "react";
import { Upload } from "lucide-react";
import { ImportPriceSheetDialog } from "@/components/product/ImportPriceSheetDialog";
import { Button } from "@/components/ui/Button";

/**
 * Nút mở dialog import cho tab BẢNG GIÁ TRẢ SUP — chọn sẵn loại giá {@code SUPPLIER}.
 *
 * <p>Tách khỏi page vì page (App Router) chỉ được chứa layout + composition, không giữ state
 * nghiệp vụ (handbook §2.7). Dialog vẫn cho đổi loại giá nếu chọn nhầm tab.
 */
export function SupplierPriceImportButton() {
  const [open, setOpen] = useState(false);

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
