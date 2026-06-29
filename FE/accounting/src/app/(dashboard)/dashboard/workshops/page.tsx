"use client";

import { useMemo, useState } from "react";
import { useLocations } from "@/features/location/hooks/use-locations";
import type { Location } from "@/features/location/schemas/location-schema";

interface TagGroup {
  tag: string;
  items: Location[];
}

/** Gom location theo tag (BE đã sắp tag → name nên gom tuần tự). */
function groupByTag(locations: Location[]): TagGroup[] {
  const groups: TagGroup[] = [];
  for (const loc of locations) {
    const last = groups[groups.length - 1];
    if (last && last.tag === loc.tag) {
      last.items.push(loc);
    } else {
      groups.push({ tag: loc.tag, items: [loc] });
    }
  }
  return groups;
}

export default function WorkshopsPage() {
  const { data, isLoading, isError, refetch, isFetching } = useLocations();
  const [query, setQuery] = useState("");

  // Lọc theo tag HOẶC tên xưởng (không phân biệt hoa thường) rồi gom nhóm.
  const groups = useMemo(() => {
    const q = query.trim().toLowerCase();
    const filtered = q
      ? (data ?? []).filter(
          (l) => l.tag.toLowerCase().includes(q) || l.name.toLowerCase().includes(q),
        )
      : (data ?? []);
    return groupByTag(filtered);
  }, [data, query]);

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-brand-navy">Danh sách xưởng</h1>
          <p className="mt-1 text-sm text-zinc-500">
            Các xưởng (location) gom theo tag. 1 tag có thể gồm nhiều location.
          </p>
        </div>
        <RefreshButton onClick={() => void refetch()} disabled={isFetching} />
      </div>

      {!isLoading && !isError && (data?.length ?? 0) > 0 ? (
        <input
          type="search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Tìm theo tag hoặc tên xưởng..."
          aria-label="Tìm theo tag hoặc tên xưởng"
          className="w-full max-w-sm rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
        />
      ) : null}

      {isLoading ? (
        <p className="text-sm text-zinc-500">Đang tải danh sách xưởng...</p>
      ) : isError ? (
        <div className="flex flex-col items-start gap-2 rounded-md bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được danh sách xưởng.</span>
          <RefreshButton label="Thử lại" onClick={() => void refetch()} disabled={isFetching} />
        </div>
      ) : groups.length === 0 ? (
        <p className="text-sm text-zinc-500">
          {query.trim() ? `Không tìm thấy xưởng khớp "${query.trim()}".` : "Chưa có xưởng nào."}
        </p>
      ) : (
        <div className="overflow-x-auto rounded-md border border-zinc-200">
          <table className="w-full border-collapse text-sm">
            <thead>
              <tr className="bg-zinc-50 text-left text-zinc-600">
                <Th>Tag</Th>
                <Th>Location ID</Th>
                <Th>Tên xưởng</Th>
                <Th>Thông tin</Th>
              </tr>
            </thead>
            <tbody>
              {groups.map((group) =>
                group.items.map((loc, idx) => (
                  <tr key={loc.id} className="border-t border-zinc-200 hover:bg-zinc-50">
                    {idx === 0 ? (
                      <td
                        rowSpan={group.items.length}
                        className="border-r border-zinc-200 bg-zinc-50/60 px-3 py-2 align-top font-medium text-brand-navy"
                      >
                        {group.tag}
                        <span className="ml-1 text-xs font-normal text-zinc-400">
                          ({group.items.length})
                        </span>
                      </td>
                    ) : null}
                    <td className="border-r border-zinc-200 px-3 py-2 font-mono text-xs text-zinc-600">
                      {loc.id}
                    </td>
                    <td className="border-r border-zinc-200 px-3 py-2">{loc.name}</td>
                    <td className="px-3 py-2 text-zinc-600">{loc.info ?? "—"}</td>
                  </tr>
                )),
              )}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}

function Th({ children }: { children: React.ReactNode }) {
  return <th className="border-b border-zinc-200 px-3 py-2 font-semibold">{children}</th>;
}

function RefreshButton({
  onClick,
  disabled,
  label = "Tải lại",
}: {
  onClick: () => void;
  disabled: boolean;
  label?: string;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={disabled}
      className="shrink-0 rounded-md border border-zinc-300 px-3 py-1.5 text-sm font-medium text-zinc-700 transition-colors hover:bg-zinc-100 disabled:cursor-not-allowed disabled:opacity-50"
    >
      {label}
    </button>
  );
}
