import type { AmountPair, CatalogColumns, ProductRow } from "../schemas/product-schema";

/** 1 cột giá (leaf): cách lấy giá trị từ 1 dòng + nhãn + nhóm để vẽ header. */
export interface PriceColumn {
  key: string;
  group: string;
  label: string;
  get: (row: ProductRow) => string;
}

const TIER_LABEL: Record<string, string> = {
  STARTER: "Starter",
  BRONZE: "Bronze",
  SILVER: "Silver",
  GOLD: "Gold",
  PLATINUM: "Platinum",
  DIAMOND: "Diamond",
  TIER_6: "Tier 6",
};
const METHOD_ORDER = ["ECONOMY", "STANDARD", "EXPRESS", "PRIORITY_EXPRESS"];

function fmt(n: number | null | undefined): string {
  return n == null ? "" : String(n);
}

function pairValue(p: AmountPair | undefined, which: "first" | "adding"): string {
  return p ? fmt(p[which]) : "";
}

function humanize(key: string): string {
  return key
    .replace(/_/g, " ")
    .toLowerCase()
    .replace(/\b\w/g, (c) => c.toUpperCase());
}

function splitMethodZone(key: string): [string, string] {
  for (const m of METHOD_ORDER) {
    if (key.startsWith(`${m}_`)) {
      return [m, key.slice(m.length + 1)];
    }
  }
  const i = key.indexOf("_");
  return i < 0 ? [key, ""] : [key.slice(0, i), key.slice(i + 1)];
}

/**
 * Dựng cột giá từ bộ cột CỐ ĐỊNH (BE trả union toàn DB) — mọi trang cùng cấu trúc; product thiếu
 * loại nào thì ô để trống. Thứ tự: tier → side fee → addon (1st/thêm) → shipping (1st/thêm).
 */
export function buildPriceColumns(columns: CatalogColumns): PriceColumn[] {
  const cols: PriceColumn[] = [];

  columns.tiers.forEach((k) =>
    cols.push({
      key: `tier:${k}`,
      group: "Giá bán (tier)",
      label: TIER_LABEL[k] ?? k,
      get: (r) => fmt(r.prices.tiers[k]),
    }),
  );

  columns.addons.forEach((k) => {
    cols.push({
      key: `addon:${k}:1`,
      group: "Phụ phí",
      label: `${humanize(k)} (1st)`,
      get: (r) => pairValue(r.prices.addons[k], "first"),
    });
    cols.push({
      key: `addon:${k}:a`,
      group: "Phụ phí",
      label: `${humanize(k)} (thêm)`,
      get: (r) => pairValue(r.prices.addons[k], "adding"),
    });
  });

  columns.sideFees.forEach((k) =>
    cols.push({
      key: `side:${k}`,
      group: "Phí in thêm mặt",
      label: humanize(k),
      get: (r) => fmt(r.prices.sideFees[k]),
    }),
  );

  columns.shipping.forEach((k) => {
    const [m, z] = splitMethodZone(k);
    const label = `${humanize(m)} · ${z}`;
    cols.push({
      key: `ship:${k}:1`,
      group: "Shipping",
      label: `${label} (1st)`,
      get: (r) => pairValue(r.prices.shipping[k], "first"),
    });
    cols.push({
      key: `ship:${k}:a`,
      group: "Shipping",
      label: `${label} (thêm)`,
      get: (r) => pairValue(r.prices.shipping[k], "adding"),
    });
  });

  return cols;
}
