"use client";

import { useMemo, useState } from "react";
import { Edit3, Filter, RefreshCw, Save, XCircle } from "lucide-react";
import { WorkshopStats } from "@/components/location/WorkshopStats";
import { WorkshopTable, type TagGroup } from "@/components/location/WorkshopTable";
import { Button } from "@/components/ui/Button";
import { SearchBar } from "@/components/ui/SearchBar";
import {
  useLocations,
  useUpdateLocationFlags,
} from "@/features/location/hooks/use-locations";
import type { Location } from "@/features/location/schemas/location-schema";
import { useIsAdmin } from "@/stores/auth-store";

/** Gom location theo tag. Tag thuộc EU/US/UK khi mọi xưởng trong tag thuộc khu vực đó. */
function groupByTag(locations: Location[]): TagGroup[] {
  const groups: TagGroup[] = [];
  for (const loc of locations) {
    const last = groups[groups.length - 1];
    if (last && last.tag === loc.tag) {
      last.items.push(loc);
      last.eu = last.eu && loc.eu;
      last.us = last.us && loc.us;
      last.uk = last.uk && loc.uk;
    } else {
      groups.push({ tag: loc.tag, items: [loc], eu: loc.eu, us: loc.us, uk: loc.uk });
    }
  }
  return groups;
}

export default function WorkshopsPage() {
  const { data, isLoading, isError, refetch, isFetching } = useLocations();
  const [query, setQuery] = useState("");
  const [filterType, setFilterType] = useState<"all" | "eu" | "us" | "uk" | "other">("all");

  const [draft, setDraft] = useState<Record<
    string,
    { eu: boolean; us: boolean; uk: boolean }
  > | null>(null);
  const saveFlags = useUpdateLocationFlags();

  const flagsByTag = useMemo(() => {
    const map: Record<string, { eu: boolean; us: boolean; uk: boolean }> = {};
    for (const group of groupByTag(data ?? [])) {
      map[group.tag] = { eu: group.eu, us: group.us, uk: group.uk };
    }
    return map;
  }, [data]);

  const groups = useMemo(() => {
    const q = query.trim().toLowerCase();
    let filtered = data ?? [];

    if (filterType === "eu") {
      filtered = filtered.filter((l) => l.eu);
    } else if (filterType === "us") {
      filtered = filtered.filter((l) => l.us);
    } else if (filterType === "uk") {
      filtered = filtered.filter((l) => l.uk);
    } else if (filterType === "other") {
      filtered = filtered.filter((l) => !l.eu && !l.us && !l.uk);
    }

    if (q) {
      filtered = filtered.filter(
        (l) => l.tag.toLowerCase().includes(q) || l.name.toLowerCase().includes(q),
      );
    }

    return groupByTag(filtered);
  }, [data, query, filterType]);

  const isEditing = draft !== null;
  // Sửa cờ khu vực chỉ dành cho quản trị viên (BE chặn PATCH /locations/flags bằng @PreAuthorize).
  // Ẩn nút để kế toán viên không bấm vào rồi nhận 403 — xem/lọc/tìm thì vẫn dùng bình thường.
  const isAdmin = useIsAdmin();

  /** 3 khu vực loại trừ nhau: bật 1 cờ thì 2 cờ còn lại tự tắt (BE cũng validate lại). */
  const handleToggleRegion = (
    tag: string,
    region: "eu" | "us" | "uk",
    checked: boolean,
  ): void => {
    const current = draft ?? flagsByTag;
    const flags = current[tag] ?? { eu: false, us: false, uk: false };
    setDraft({
      ...current,
      [tag]: {
        eu: region === "eu" ? checked : checked ? false : flags.eu,
        us: region === "us" ? checked : checked ? false : flags.us,
        uk: region === "uk" ? checked : checked ? false : flags.uk,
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
        return d?.eu !== o?.eu || d?.us !== o?.us || d?.uk !== o?.uk;
      })
      .map((tag) => ({
        tag,
        eu: draft[tag]?.eu ?? false,
        us: draft[tag]?.us ?? false,
        uk: draft[tag]?.uk ?? false,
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
  const tagCount = useMemo(() => groupByTag(data ?? []).length, [data]);

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-brand-navy">Danh sách xưởng</h1>
          <p className="mt-1 text-sm text-zinc-500">
            Quản lý và phân loại khu vực xưởng (EU / US / UK) gom theo nhóm Tag.
          </p>
        </div>
        <div className="flex shrink-0 items-center gap-2.5">
          {hasData &&
            isAdmin &&
            (isEditing ? (
              <>
                <Button
                  variant="outline"
                  leftIcon={<XCircle className="h-4 w-4 text-zinc-500" />}
                  onClick={() => setDraft(null)}
                  disabled={saveFlags.isPending}
                >
                  Hủy
                </Button>
                <Button
                  variant="primary"
                  leftIcon={<Save className="h-4 w-4" />}
                  onClick={handleSave}
                  loading={saveFlags.isPending}
                >
                  Lưu thay đổi
                </Button>
              </>
            ) : (
              <Button
                variant="outline"
                leftIcon={<Edit3 className="h-4 w-4 text-brand" />}
                onClick={() => setDraft(flagsByTag)}
                disabled={isFetching}
              >
                Chỉnh sửa
              </Button>
            ))}
          <Button
            variant="ghost"
            leftIcon={<RefreshCw className={`h-4 w-4 ${isFetching ? "animate-spin text-brand" : ""}`} />}
            onClick={() => void refetch()}
            disabled={isFetching || isEditing}
          >
            Tải lại
          </Button>
        </div>
      </div>

      {hasData ? <WorkshopStats locations={data ?? []} tagCount={tagCount} /> : null}

      {saveFlags.isError ? (
        <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          Lưu cờ EU/US/UK thất bại. Vui lòng kiểm tra lại kết nối và thử lại.
        </div>
      ) : null}

      {hasData ? (
        <div className="flex flex-col gap-3 rounded-xl border border-zinc-200/80 bg-white p-3.5 shadow-2xs sm:flex-row sm:items-center sm:justify-between">
          <SearchBar
            value={query}
            onChange={setQuery}
            placeholder="Tìm theo Tag hoặc Tên xưởng..."
            ariaLabel="Tìm theo Tag hoặc Tên xưởng"
            className="w-full sm:max-w-xs"
          />
          <div className="flex items-center gap-2">
            <Filter className="h-4 w-4 text-zinc-400 shrink-0" />
            <select
              value={filterType}
              onChange={(e) =>
                setFilterType(e.target.value as "all" | "eu" | "us" | "uk" | "other")
              }
              aria-label="Lọc theo khu vực"
              className="rounded-lg border border-zinc-200 bg-white px-3 py-2 text-sm text-zinc-700 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20"
            >
              <option value="all">Tất cả khu vực</option>
              <option value="eu">Thuộc EU</option>
              <option value="us">Thuộc US</option>
              <option value="uk">Thuộc UK</option>
              <option value="other">Khu vực khác</option>
            </select>
          </div>
        </div>
      ) : null}

      {isLoading ? (
        <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Đang tải danh sách xưởng...
        </div>
      ) : isError ? (
        <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được danh sách xưởng.</span>
          <Button variant="outline" size="sm" onClick={() => void refetch()} disabled={isFetching}>
            Thử lại
          </Button>
        </div>
      ) : groups.length === 0 ? (
        <div className="flex h-32 flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>{query.trim() ? `Không tìm thấy xưởng khớp "${query.trim()}".` : "Chưa có dữ liệu xưởng nào."}</p>
        </div>
      ) : (
        <WorkshopTable
          groups={groups}
          isEditing={isEditing}
          isSaving={saveFlags.isPending}
          draft={draft}
          onToggleEu={(tag, checked) => handleToggleRegion(tag, "eu", checked)}
          onToggleUs={(tag, checked) => handleToggleRegion(tag, "us", checked)}
          onToggleUk={(tag, checked) => handleToggleRegion(tag, "uk", checked)}
        />
      )}
    </div>
  );
}
