import type {
  AmountPair,
  CatalogColumns,
  ProductGroup,
  ProductRow,
} from "../schemas/product-schema";

/** Có giá trị thật? null/undefined = "Na"/chưa import → coi như không có. */
function has(n: number | null | undefined): boolean {
  return n != null;
}

/**
 * MỌI dòng bảng đang vẽ ra giá: dòng summary của từng nhóm + dòng SKU của nhóm đang bung. Phải gom
 * đủ cả hai vì {@link buildPriceColumns} ẩn cột không có giá — sót nguồn nào là ẩn nhầm cột mà bên
 * trong lại có số. Thà hiện dư cột (khi bung nhóm) còn hơn giấu mất một con số có thật.
 */
export function visiblePriceRows(
  groups: ProductGroup[],
  variants: ProductRow[] | undefined,
): ProductRow[] {
  return [...groups.flatMap((g) => g.rows), ...(variants ?? [])];
}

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
 * Dựng cột giá. tier + shipping giữ nguyên bộ cột BE trả. Riêng **phụ phí** và **phí in thêm mặt**:
 * BE trả union TOÀN DB (mọi xưởng) nên lọc 1 xưởng vẫn phải xem hàng chục cột rỗng → chỉ giữ cột
 * CÓ ÍT NHẤT 1 Ô CÓ GIÁ trong {@link rows}, giống cách cột shipping đã làm (BE chỉ trả method-zone
 * có giá trong tập đang xem). Thứ tự vẫn theo bộ cột BE (đã sắp sẵn), chỉ bỏ bớt.
 *
 * Cột "(thêm)" của phụ phí cũng chỉ hiện khi thực sự có giá adding — phần lớn dịch vụ (ProActive,
 * Packing Slip, Sticker…) chỉ có 1 mức giá nên cột này luôn rỗng.
 *
 * @param rows mọi dòng đang hiển thị (dòng summary + variant đã mở nếu có). Rỗng → không cột nào.
 */
export function buildPriceColumns(columns: CatalogColumns, rows: ProductRow[]): PriceColumn[] {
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
    const pairs = rows.map((r) => r.prices.addons[k]);
    if (pairs.some((p) => has(p?.first))) {
      cols.push({
        key: `addon:${k}:1`,
        group: "Phụ phí",
        label: `${humanize(k)} (1st)`,
        get: (r) => pairValue(r.prices.addons[k], "first"),
      });
    }
    if (pairs.some((p) => has(p?.adding))) {
      cols.push({
        key: `addon:${k}:a`,
        group: "Phụ phí",
        label: `${humanize(k)} (thêm)`,
        get: (r) => pairValue(r.prices.addons[k], "adding"),
      });
    }
  });

  columns.sideFees
    .filter((k) => rows.some((r) => has(r.prices.sideFees[k])))
    .forEach((k) =>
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
