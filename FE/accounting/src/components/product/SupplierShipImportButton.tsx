"use client";

import { useState } from "react";
import { Upload } from "lucide-react";
import { ImportSupplierShipDialog } from "@/components/product/ImportSupplierShipDialog";
import { Button } from "@/components/ui/Button";

/** Nút mở dialog import giá ship trả sup — state để ở đây để page chỉ còn layout (§2.7). */
export function SupplierShipImportButton() {
  const [open, setOpen] = useState(false);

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
