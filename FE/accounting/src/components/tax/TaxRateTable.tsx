import { useState, useMemo } from "react";
import { Globe2, Landmark } from "lucide-react";
import { SearchBar } from "@/components/ui/SearchBar";
import { Badge } from "@/components/ui/Badge";

/** 1 dòng thuế suất đã chuẩn hóa cho bảng (rate = phân số, vd 0.2). */
export interface TaxRateRow {
  readonly code: string;
  readonly name: string;
  readonly rate: number;
}

function formatRate(rate: number): string {
  const pct = rate * 100;
  return `${Number(pct.toFixed(2))}%`;
}

interface TaxRateTableProps {
  rows: readonly TaxRateRow[];
  nameHeader: string;
  type?: "eu" | "us";
}

/**
 * Bảng tham chiếu thuế suất (EU / US) hỗ trợ SearchBar tra cứu nhanh Nước/Bang hoặc mã ISO.
 */
export function TaxRateTable({ rows, nameHeader, type = "eu" }: TaxRateTableProps) {
  const [search, setSearch] = useState("");

  const filteredRows = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) {
      return rows;
    }
    return rows.filter(
      (r) => r.name.toLowerCase().includes(q) || r.code.toLowerCase().includes(q),
    );
  }, [rows, search]);

  const IconComponent = type === "eu" ? Globe2 : Landmark;

  return (
    <div className="flex flex-col gap-3">
      <div className="flex items-center justify-between gap-3">
        <SearchBar
          value={search}
          onChange={setSearch}
          placeholder={`Tìm theo tên ${nameHeader.toLowerCase()} hoặc mã...`}
          ariaLabel={`Tìm theo tên ${nameHeader.toLowerCase()} hoặc mã`}
          className="w-full sm:max-w-xs"
        />
        <span className="text-xs text-zinc-500 font-medium hidden sm:inline">
          Hiển thị <strong>{filteredRows.length}</strong> / <strong>{rows.length}</strong> {nameHeader.toLowerCase()}
        </span>
      </div>

      <div className="overflow-hidden rounded-xl border border-zinc-200/80 bg-white shadow-xs">
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="border-b border-zinc-200 bg-zinc-50/80 text-left text-xs font-semibold uppercase tracking-wider text-zinc-600">
                <th className="px-4 py-3">{nameHeader}</th>
                <th className="px-4 py-3">Mã ISO</th>
                <th className="px-4 py-3 text-right">Tax Rate (%)</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-zinc-100">
              {filteredRows.map((r) => (
                <tr key={r.code} className="transition-colors hover:bg-zinc-50/80">
                  <td className="whitespace-nowrap px-4 py-3 font-medium text-zinc-800">
                    <div className="flex items-center gap-2">
                      <IconComponent className="h-4 w-4 text-zinc-400 shrink-0" />
                      <span>{r.name}</span>
                    </div>
                  </td>
                  <td className="whitespace-nowrap px-4 py-3">
                    <Badge variant="neutral" className="font-mono text-xs font-semibold">
                      {r.code}
                    </Badge>
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-right font-mono font-bold text-brand-navy">
                    <span className="inline-block rounded-md bg-orange-50 px-2 py-0.5 text-xs text-brand border border-orange-200/60">
                      {formatRate(r.rate)}
                    </span>
                  </td>
                </tr>
              ))}
              {filteredRows.length === 0 ? (
                <tr>
                  <td colSpan={3} className="px-4 py-8 text-center text-sm text-zinc-500">
                    Không tìm thấy {nameHeader.toLowerCase()} nào khớp với từ khóa &quot;{search}&quot;.
                  </td>
                </tr>
              ) : null}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
