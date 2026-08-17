import { Building2, Crown, Globe2, MapPin, Tag } from "lucide-react";
import type { Location } from "@/features/location/schemas/location-schema";

interface WorkshopStatsProps {
  locations: Location[];
  tagCount: number;
}

export function WorkshopStats({ locations, tagCount }: WorkshopStatsProps) {
  const totalCount = locations.length;
  const euCount = locations.filter((l) => l.eu).length;
  const usCount = locations.filter((l) => l.us).length;
  const ukCount = locations.filter((l) => l.uk).length;

  return (
    <div className="grid grid-cols-2 gap-3 sm:grid-cols-5">
      <StatCard
        label="Tổng xưởng"
        value={totalCount}
        icon={<Building2 className="h-5 w-5 text-brand" />}
        bgColor="bg-orange-50/60"
        borderColor="border-orange-100"
      />
      <StatCard
        label="Số nhóm Tag"
        value={tagCount}
        icon={<Tag className="h-5 w-5 text-indigo-600" />}
        bgColor="bg-indigo-50/60"
        borderColor="border-indigo-100"
      />
      <StatCard
        label="Xưởng thuộc EU"
        value={euCount}
        icon={<Globe2 className="h-5 w-5 text-emerald-600" />}
        bgColor="bg-emerald-50/60"
        borderColor="border-emerald-100"
      />
      <StatCard
        label="Xưởng thuộc US"
        value={usCount}
        icon={<MapPin className="h-5 w-5 text-sky-600" />}
        bgColor="bg-sky-50/60"
        borderColor="border-sky-100"
      />
      <StatCard
        label="Xưởng thuộc UK"
        value={ukCount}
        icon={<Crown className="h-5 w-5 text-violet-600" />}
        bgColor="bg-violet-50/60"
        borderColor="border-violet-100"
      />
    </div>
  );
}

function StatCard({
  label,
  value,
  icon,
  bgColor,
  borderColor,
}: {
  label: string;
  value: number;
  icon: React.ReactNode;
  bgColor: string;
  borderColor: string;
}) {
  return (
    <div
      className={`flex items-center justify-between rounded-xl border ${borderColor} ${bgColor} p-3.5 shadow-2xs transition-all hover:shadow-xs`}
    >
      <div>
        <p className="text-xs font-medium text-zinc-500">{label}</p>
        <p className="mt-1 text-xl font-bold text-zinc-900">{value}</p>
      </div>
      <div className="rounded-lg bg-white/80 p-2 shadow-2xs">{icon}</div>
    </div>
  );
}
