import { Pagination } from "@/components/ui/Pagination";

interface SaleReportTableProps {
  headers: string[];
  pageRows: string[][];
  page: number;
  totalPages: number;
  totalRows: number;
  onPageChange: (nextPage: number) => void;
}

export function SaleReportTable({
  headers,
  pageRows,
  page,
  totalPages,
  totalRows,
  onPageChange,
}: SaleReportTableProps) {
  return (
    <div className="flex flex-col gap-4">
      <div className="max-h-[72vh] overflow-auto rounded-xl border border-zinc-200/80 bg-white shadow-xs">
        <table className="w-max border-separate border-spacing-0 text-xs">
          <thead>
            <tr>
              {headers.map((h) => (
                <th
                  key={h}
                  style={{ position: "sticky", top: 0, zIndex: 20 }}
                  className="whitespace-nowrap border-r border-b border-zinc-200 bg-slate-100 px-3 py-2.5 text-left font-bold text-slate-800 shadow-2xs"
                >
                  {h}
                </th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y divide-zinc-100">
            {pageRows.map((row, rIdx) => (
              <tr key={rIdx} className="hover:bg-orange-50/40 transition-colors">
                {row.map((cell, cIdx) => (
                  <td
                    key={headers[cIdx] ?? cIdx}
                    className="whitespace-nowrap border-r border-b border-zinc-200 bg-white px-3 py-2 font-mono text-xs text-zinc-800"
                    title={cell}
                  >
                    {cell === "" ? "—" : cell}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <Pagination
        page={page}
        totalPages={totalPages}
        totalElements={totalRows}
        onPageChange={onPageChange}
        itemLabel="dòng kết quả"
      />
    </div>
  );
}
