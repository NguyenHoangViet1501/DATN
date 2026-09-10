interface ImportTaxCatalogHeaderProps {
  calcType: "quantity" | "package";
  /** Cột "Hành động" chỉ hiện với quản trị viên — người khác không có nút nào để bấm. */
  canDelete: boolean;
}

export function ImportTaxCatalogHeader({ calcType, canDelete }: ImportTaxCatalogHeaderProps) {
  return (
    <thead>
      <tr className="border-b border-zinc-200 bg-slate-100 text-left font-bold text-slate-800 shadow-2xs">
        <th style={{ position: "sticky", top: 0, zIndex: 20 }} className="bg-slate-100 px-3 py-2.5 border-b border-zinc-200 border-r border-zinc-200">
          Category
        </th>
        <th style={{ position: "sticky", top: 0, zIndex: 20 }} className="bg-slate-100 px-3 py-2.5 border-b border-zinc-200 border-r border-zinc-200">
          Product
        </th>
        <th style={{ position: "sticky", top: 0, zIndex: 20 }} className="bg-slate-100 px-3 py-2.5 border-b border-zinc-200 border-r border-zinc-200">
          Size
        </th>
        <th style={{ position: "sticky", top: 0, zIndex: 20 }} className="bg-slate-100 px-3 py-2.5 border-b border-zinc-200 border-r border-zinc-200">
          Color
        </th>
        <th style={{ position: "sticky", top: 0, zIndex: 20 }} className="bg-slate-100 px-3 py-2.5 border-b border-zinc-200 border-r border-zinc-200">
          Short code
        </th>
        <th style={{ position: "sticky", top: 0, zIndex: 20 }} className="bg-slate-100 px-3 py-2.5 border-b border-zinc-200 border-r-2 border-r-slate-300">
          Location
        </th>
        <th style={{ position: "sticky", top: 0, zIndex: 20 }} className="bg-slate-100 px-3 py-2.5 border-b border-zinc-200 border-r border-zinc-200 text-right whitespace-nowrap">
          {calcType === "quantity" ? "Tax US" : "Tax EU"}
        </th>
        <th style={{ position: "sticky", top: 0, zIndex: 20 }} className="bg-slate-100 px-3 py-2.5 border-b border-zinc-200 border-r border-zinc-200 text-right whitespace-nowrap">
          Tax WW
        </th>
        {canDelete ? (
          <th style={{ position: "sticky", top: 0, zIndex: 20 }} className="bg-slate-100 px-3 py-2.5 border-b border-zinc-200 text-center whitespace-nowrap">
            Hành động
          </th>
        ) : null}
      </tr>
    </thead>
  );
}
