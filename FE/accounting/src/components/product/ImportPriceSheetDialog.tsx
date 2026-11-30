"use client";

import { useCallback, useState } from "react";
import { Upload } from "lucide-react";
import { PriceSheetImportPanel } from "@/components/product/PriceSheetImportPanel";
import type { ImportKind } from "@/components/product/PriceKindPicker";
import { Modal } from "@/components/ui/Modal";

interface Props {
  open: boolean;
  onClose: () => void;
  /** Loại giá chọn sẵn khi mở dialog (tab KM mở sẵn PROMOTION). Mặc định FACTORY. */
  defaultSource?: ImportKind;
}

/** Dialog riêng "Nhập bảng giá" — dùng ở trang Khuyến mãi và Bảng giá trả sup. */
export function ImportPriceSheetDialog({ open, onClose, defaultSource = "FACTORY" }: Props) {
  const [running, setRunning] = useState(false);
  // useCallback: panel gọi trong useEffect nên hàm phải ổn định, tránh vòng lặp render (§2.7).
  const handleRunningChange = useCallback((next: boolean) => setRunning(next), []);
  const close = useCallback(() => {
    if (!running) {
      onClose();
    }
  }, [running, onClose]);

  return (
    <Modal
      open={open}
      onClose={close}
      closeDisabled={running}
      title="Nhập bảng giá"
      description="Nạp giá xưởng, giá khuyến mãi hoặc giá trả sup từ file CSV."
      icon={<Upload className="h-4 w-4" />}
    >
      <PriceSheetImportPanel
        defaultSource={defaultSource}
        onClose={close}
        onRunningChange={handleRunningChange}
      />
    </Modal>
  );
}
