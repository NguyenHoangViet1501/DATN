import { type ReactNode } from "react";

/** 1 dòng thuế suất đã chuẩn hóa cho bảng (rate = phân số, vd 0.2). */
export interface TaxRateRow {
  readonly code: string;
  readonly name: string;
  readonly rate: number;
}

/** Phân số → chuỗi % gọn (0.2 → "20%", 0.255 → "25.5%"). Bỏ số 0 thừa sau dấu phẩy. */
function formatRate(rate: number): string {
  const pct = rate * 100;
  return `${Number(pct.toFixed(2))}%`;
}

/**
 * Bảng tham chiếu thuế suất (Destination / Viết tắt / Tax rate) — khớp layout ảnh. Dùng chung cho
 * cả EU và US. {@code nameHeader} đổi theo ngữ cảnh ("Destination" / "Bang").
 */
export function TaxRateTable({
  rows,
  nameHeader,
}: {
  rows: readonly TaxRateRow[];
  nameHeader: string;
}) {
  return (
    <div className="overflow-x-auto rounded-md border border-zinc-200">
      <table className="w-full text-sm">
        <thead>
          <tr className="border-b border-zinc-200 bg-zinc-100 text-left text-zinc-600">
            <Th>{nameHeader}</Th>
            <Th>Viết tắt</Th>
            <Th align="right">Tax rate</Th>
          </tr>
        </thead>
        <tbody>
          {rows.map((r) => (
            <tr key={r.code} className="border-b border-zinc-100 last:border-0 hover:bg-zinc-50">
              <Td>{r.name}</Td>
              <Td mono>{r.code}</Td>
              <Td align="right" mono>
                {formatRate(r.rate)}
              </Td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function Th({ children, align }: { children: ReactNode; align?: "right" }) {
  return (
    <th
      className={`whitespace-nowrap px-3 py-2 font-semibold ${align === "right" ? "text-right" : ""}`}
    >
      {children}
    </th>
  );
}

function Td({ children, mono, align }: { children: ReactNode; mono?: boolean; align?: "right" }) {
  return (
    <td
      className={`whitespace-nowrap px-3 py-2 text-zinc-700 ${mono ? "font-mono" : ""} ${
        align === "right" ? "text-right" : ""
      }`}
    >
      {children}
    </td>
  );
}
