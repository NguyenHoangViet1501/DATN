import { Crown, Globe2, MapPin } from "lucide-react";
import { Badge } from "@/components/ui/Badge";
import type { Location } from "@/features/location/schemas/location-schema";

export interface TagGroup {
  tag: string;
  items: Location[];
  eu: boolean;
  us: boolean;
  uk: boolean;
}

interface WorkshopTableProps {
  groups: TagGroup[];
  isEditing: boolean;
  isSaving: boolean;
  draft: Record<string, { eu: boolean; us: boolean; uk: boolean }> | null;
  onToggleEu: (tag: string, checked: boolean) => void;
  onToggleUs: (tag: string, checked: boolean) => void;
  onToggleUk: (tag: string, checked: boolean) => void;
}

export function WorkshopTable({
  groups,
  isEditing,
  isSaving,
  draft,
  onToggleEu,
  onToggleUs,
  onToggleUk,
}: WorkshopTableProps) {
  return (
    <div className="overflow-hidden rounded-xl border border-zinc-200/80 bg-white shadow-xs">
      <div className="overflow-x-auto">
        <table className="w-full border-collapse text-sm">
          <thead>
            <tr className="border-b border-zinc-200 bg-zinc-50/80 text-left text-xs font-semibold uppercase tracking-wider text-zinc-600">
              <th className="px-4 py-3">Tag</th>
              <th className="px-4 py-3 text-center">Thuộc EU</th>
              <th className="px-4 py-3 text-center">Thuộc US</th>
              <th className="px-4 py-3 text-center">Thuộc UK</th>
              <th className="px-4 py-3">Tên xưởng</th>
              <th className="px-4 py-3">Thông tin</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-zinc-100">
            {groups.map((group) => {
              const isEuChecked = isEditing ? (draft?.[group.tag]?.eu ?? false) : group.eu;
              const isUsChecked = isEditing ? (draft?.[group.tag]?.us ?? false) : group.us;
              const isUkChecked = isEditing ? (draft?.[group.tag]?.uk ?? false) : group.uk;

              return group.items.map((loc, idx) => (
                <tr
                  key={loc.id}
                  className={`transition-colors hover:bg-zinc-50/80 ${
                    isEditing ? "bg-amber-50/20" : ""
                  }`}
                >
                  {idx === 0 ? (
                    <>
                      <td
                        rowSpan={group.items.length}
                        className="border-r border-zinc-200/80 bg-zinc-50/50 px-4 py-3 align-top font-semibold text-brand-navy"
                      >
                        <div className="flex items-center gap-1.5">
                          <span className="text-zinc-900">{group.tag}</span>
                          <span className="rounded-full bg-zinc-200/60 px-2 py-0.5 text-2xs font-normal text-zinc-600">
                            {group.items.length} xưởng
                          </span>
                        </div>
                      </td>
                      <td
                        rowSpan={group.items.length}
                        className="border-r border-zinc-200/80 px-4 py-3 text-center align-middle"
                      >
                        <div className="flex items-center justify-center gap-2">
                          <input
                            type="checkbox"
                            checked={isEuChecked}
                            disabled={!isEditing || isSaving}
                            onChange={(e) => onToggleEu(group.tag, e.target.checked)}
                            aria-label={`Xưởng tag ${group.tag} thuộc EU`}
                            className={`h-4 w-4 rounded-sm border-zinc-300 text-emerald-600 focus:ring-emerald-500 ${
                              isEditing ? "cursor-pointer" : "opacity-50 cursor-not-allowed"
                            }`}
                          />
                          {isEuChecked ? (
                            <Badge variant="success" icon={<Globe2 className="h-3 w-3" />}>
                              EU
                            </Badge>
                          ) : null}
                        </div>
                      </td>
                      <td
                        rowSpan={group.items.length}
                        className="border-r border-zinc-200/80 px-4 py-3 text-center align-middle"
                      >
                        <div className="flex items-center justify-center gap-2">
                          <input
                            type="checkbox"
                            checked={isUsChecked}
                            disabled={!isEditing || isSaving}
                            onChange={(e) => onToggleUs(group.tag, e.target.checked)}
                            aria-label={`Xưởng tag ${group.tag} thuộc US`}
                            className={`h-4 w-4 rounded-sm border-zinc-300 text-sky-600 focus:ring-sky-500 ${
                              isEditing ? "cursor-pointer" : "opacity-50 cursor-not-allowed"
                            }`}
                          />
                          {isUsChecked ? (
                            <Badge variant="info" icon={<MapPin className="h-3 w-3" />}>
                              US
                            </Badge>
                          ) : null}
                        </div>
                      </td>
                      <td
                        rowSpan={group.items.length}
                        className="border-r border-zinc-200/80 px-4 py-3 text-center align-middle"
                      >
                        <div className="flex items-center justify-center gap-2">
                          <input
                            type="checkbox"
                            checked={isUkChecked}
                            disabled={!isEditing || isSaving}
                            onChange={(e) => onToggleUk(group.tag, e.target.checked)}
                            aria-label={`Xưởng tag ${group.tag} thuộc UK`}
                            className={`h-4 w-4 rounded-sm border-zinc-300 text-violet-600 focus:ring-violet-500 ${
                              isEditing ? "cursor-pointer" : "opacity-50 cursor-not-allowed"
                            }`}
                          />
                          {isUkChecked ? (
                            <Badge variant="diamond" icon={<Crown className="h-3 w-3" />}>
                              UK
                            </Badge>
                          ) : null}
                        </div>
                      </td>
                    </>
                  ) : null}
                  <td className="border-r border-zinc-100 px-4 py-2.5 font-medium text-zinc-800">
                    {loc.name}
                  </td>
                  <td className="px-4 py-2.5 text-xs text-zinc-500">{loc.info ?? "—"}</td>
                </tr>
              ));
            })}
          </tbody>
        </table>
      </div>
    </div>
  );
}
