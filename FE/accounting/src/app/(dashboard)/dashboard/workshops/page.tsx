"use client";

import { useMemo, useState } from "react";
import {
  useLocations,
  useUpdateLocationFlags,
} from "@/features/location/hooks/use-locations";
import type { Location } from "@/features/location/schemas/location-schema";

interface TagGroup {
  tag: string;
  items: Location[];
  eu: boolean;
  us: boolean;
}

/** Gom location theo tag. Tag thuộc EU/US khi mọi xưởng thuộc EU/US. */
function groupByTag(locations: Location[]): TagGroup[] {
  const groups: TagGroup[] = [];
  for (const loc of locations) {
    const last = groups[groups.length - 1];
    if (last && last.tag === loc.tag) {
      last.items.push(loc);
      last.eu = last.eu && loc.eu;
      last.us = last.us && loc.us;
    } else {
      groups.push({ tag: loc.tag, items: [loc], eu: loc.eu, us: loc.us });
    }
  }
  return groups;
}

export default function WorkshopsPage() {
  const { data, isLoading, isError, refetch, isFetching } = useLocations();
  const [query, setQuery] = useState("");
  const [filterType, setFilterType] = useState<"all" | "eu" | "us" | "other">("all");

  // draft = null: đang xem. Khác null: đang sửa.
  const [draft, setDraft] = useState<Record<string, { eu: boolean; us: boolean }> | null>(null);
  const saveFlags = useUpdateLocationFlags();

  // Cờ EU/US gốc theo tag.
  const flagsByTag = useMemo(() => {
    const map: Record<string, { eu: boolean; us: boolean }> = {};
    for (const group of groupByTag(data ?? [])) {
      map[group.tag] = { eu: group.eu, us: group.us };
    }
    return map;
  }, [data]);

  // Lọc theo tag, tên xưởng, và khu vực (EU/US/Other) rồi gom nhóm.
  const groups = useMemo(() => {
    const q = query.trim().toLowerCase();
    let filtered = data ?? [];

    if (filterType === "eu") {
      filtered = filtered.filter((l) => l.eu);
    } else if (filterType === "us") {
      filtered = filtered.filter((l) => l.us);
    } else if (filterType === "other") {
      filtered = filtered.filter((l) => !l.eu && !l.us);
    }

    if (q) {
      filtered = filtered.filter(
        (l) => l.tag.toLowerCase().includes(q) || l.name.toLowerCase().includes(q),
      );
    }

    return groupByTag(filtered);
  }, [data, query, filterType]);

  const isEditing = draft !== null;

  const handleToggleEu = (tag: string, checked: boolean): void => {
    const current = draft ?? flagsByTag;
    const currentUs = current[tag]?.us ?? false;
    setDraft({
      ...current,
      [tag]: {
        eu: checked,
        us: checked ? false : currentUs, // Tự động bỏ US nếu tích EU
      },
    });
  };

  const handleToggleUs = (tag: string, checked: boolean): void => {
    const current = draft ?? flagsByTag;
    const currentEu = current[tag]?.eu ?? false;
    setDraft({
      ...current,
      [tag]: {
        eu: checked ? false : currentEu, // Tự động bỏ EU nếu tích US
        us: checked,
      },
    });
  };

  const handleSave = (): void => {
    if (draft === null) {
      return;
    }
    const changed = Object.keys(draft)
      .filter((tag) => {
        const d = draft[tag];
        const o = flagsByTag[tag];
        return (d?.eu !== o?.eu) || (d?.us !== o?.us);
      })
      .map((tag) => ({
        tag,
        eu: draft[tag]?.eu ?? false,
        us: draft[tag]?.us ?? false,
      }));
    if (changed.length === 0) {
      setDraft(null);
      return;
    }
    saveFlags.mutate(changed, {
      onSuccess: () => setDraft(null),
    });
  };

  const hasData = !isLoading && !isError && (data?.length ?? 0) > 0;

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-brand-navy">Danh sách xưởng</h1>
          <p className="mt-1 text-sm text-zinc-500">
            Các xưởng (location) gom theo tag. 1 tag có thể gồm nhiều location.
          </p>
        </div>
        <div className="flex shrink-0 items-center gap-2">
          {hasData &&
            (isEditing ? (
              <>
                <ActionButton
                  label="Hủy"
                  onClick={() => setDraft(null)}
                  disabled={saveFlags.isPending}
                />
                <ActionButton
                  label={saveFlags.isPending ? "Đang lưu..." : "Lưu"}
                  onClick={handleSave}
                  disabled={saveFlags.isPending}
                  primary
                />
              </>
            ) : (
              <ActionButton label="Sửa" onClick={() => setDraft(flagsByTag)} disabled={isFetching} />
            ))}
          <ActionButton
            label="Tải lại"
            onClick={() => void refetch()}
            disabled={isFetching || isEditing}
          />
        </div>
      </div>

      {saveFlags.isError ? (
        <p className="rounded-md bg-red-50 p-3 text-sm text-red-700">
          Lưu cờ EU/US thất bại. Vui lòng thử lại.
        </p>
      ) : null}

      {hasData ? (
        <div className="flex flex-wrap items-center gap-3">
          <input
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Tìm theo tag hoặc tên xưởng..."
            aria-label="Tìm theo tag hoặc tên xưởng"
            className="w-full max-w-sm rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
          />
          <select
            value={filterType}
            onChange={(e) => setFilterType(e.target.value as "all" | "eu" | "us" | "other")}
            aria-label="Lọc theo khu vực"
            className="rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
          >
            <option value="all">Tất cả khu vực</option>
            <option value="eu">Thuộc EU</option>
            <option value="us">Thuộc US</option>
            <option value="other">Khu vực khác</option>
          </select>
        </div>
      ) : null}

      {isLoading ? (
        <p className="text-sm text-zinc-500">Đang tải danh sách xưởng...</p>
      ) : isError ? (
        <div className="flex flex-col items-start gap-2 rounded-md bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được danh sách xưởng.</span>
          <ActionButton label="Thử lại" onClick={() => void refetch()} disabled={isFetching} />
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
                <Th>Thuộc EU</Th>
                <Th>Thuộc US</Th>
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
                      <>
                        <td
                          rowSpan={group.items.length}
                          className="border-r border-zinc-200 bg-zinc-50/60 px-3 py-2 align-top font-medium text-brand-navy"
                        >
                          {group.tag}
                          <span className="ml-1 text-xs font-normal text-zinc-400">
                            ({group.items.length})
                          </span>
                        </td>
                        <td
                          rowSpan={group.items.length}
                          className="border-r border-zinc-200 px-3 py-2 text-center align-top"
                        >
                          <input
                            type="checkbox"
                            checked={
                              isEditing ? (draft[group.tag]?.eu ?? false) : group.eu
                            }
                            disabled={!isEditing || saveFlags.isPending}
                            onChange={(e) => handleToggleEu(group.tag, e.target.checked)}
                            aria-label={`Xưởng tag ${group.tag} thuộc EU`}
                            className={`h-4 w-4 accent-brand ${
                              isEditing ? "cursor-pointer opacity-100" : "opacity-40"
                            }`}
                          />
                        </td>
                        <td
                          rowSpan={group.items.length}
                          className="border-r border-zinc-200 px-3 py-2 text-center align-top"
                        >
                          <input
                            type="checkbox"
                            checked={
                              isEditing ? (draft[group.tag]?.us ?? false) : group.us
                            }
                            disabled={!isEditing || saveFlags.isPending}
                            onChange={(e) => handleToggleUs(group.tag, e.target.checked)}
                            aria-label={`Xưởng tag ${group.tag} thuộc US`}
                            className={`h-4 w-4 accent-brand ${
                              isEditing ? "cursor-pointer opacity-100" : "opacity-40"
                            }`}
                          />
                        </td>
                      </>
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

function ActionButton({
  onClick,
  disabled,
  label,
  primary = false,
}: {
  onClick: () => void;
  disabled: boolean;
  label: string;
  primary?: boolean;
}) {
  const styles = primary
    ? "bg-brand text-white hover:bg-brand/90 border-brand"
    : "border-zinc-300 text-zinc-700 hover:bg-zinc-100";
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={disabled}
      className={`shrink-0 rounded-md border px-3 py-1.5 text-sm font-medium transition-colors disabled:cursor-not-allowed disabled:opacity-50 ${styles}`}
    >
      {label}
    </button>
  );
}
