import type {
  SupplierAmountPair,
  SupplierCatalogColumns,
  SupplierPriceGroup,
  SupplierPriceRow,
} from "../schemas/supplier-catalog-schema";

const METHOD_ORDER = ["ECONOMY", "STANDARD", "EXPRESS", "PRIORITY_EXPRESS"];

/** Có giá trị thật? null/undefined = "Na"/không áp dụng. */
function has(n: number | null | undefined): boolean {
  return n != null;
}

function fmt(n: number | null | undefined): string {
  return n == null ? "" : String(n);
}

function pairValue(p: SupplierAmountPair | undefined, which: "first" | "adding"): string {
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

/** 1 cột giá (leaf): nhóm header + nhãn + cách lấy giá trị từ 1 dòng. */
export interface SupplierColumn {
  key: string;
  group: string;
  label: string;
  get: (row: SupplierPriceRow) => string;
}

/** Mọi dòng đang vẽ: dòng summary + dòng SKU của nhóm đang bung (để không ẩn nhầm cột có số). */
export function visibleSupplierRows(
  groups: SupplierPriceGroup[],
  variants: SupplierPriceRow[] | undefined,
): SupplierPriceRow[] {
  return [...groups.flatMap((g) => g.rows), ...(variants ?? [])];
}

/**
 * Dựng cột bảng giá trả sup. Base (mã sup, weight, blank price) luôn hiện. Phí mặt in / dịch vụ
 * thêm / shipping: BE trả union toàn DB nên chỉ giữ cột CÓ ít nhất 1 ô có giá trong {@code rows}
 * (lọc 1 xưởng không phải xem hàng chục cột rỗng). Cột "(thêm)" chỉ hiện khi thực sự có giá
 * adding.
 */
export function buildSupplierColumns(
  columns: SupplierCatalogColumns,
  rows: SupplierPriceRow[],
): SupplierColumn[] {
  const cols: SupplierColumn[] = [
    {
      key: "base:sup",
      group: "Base",
      label: "Mã sup base",
      get: (r) => r.prices.supBaseCode ?? "",
    },
    { key: "base:oz", group: "Base", label: "Weight (oz)", get: (r) => fmt(r.prices.weightOz) },
    { key: "base:g", group: "Base", label: "Weight (gram)", get: (r) => fmt(r.prices.weightGram) },
    {
      key: "base:blank",
      group: "Base",
      label: "Blank price",
      get: (r) => fmt(r.prices.blankPrice),
    },
  ];

  columns.printFees
    .filter((k) => rows.some((r) => has(r.prices.printFees[k])))
    .forEach((k) =>
      cols.push({
        key: `print:${k}`,
        group: "Phí mặt in",
        label: humanize(k),
        get: (r) => fmt(r.prices.printFees[k]),
      }),
    );

  columns.addons.forEach((k) => {
    const pairs = rows.map((r) => r.prices.addons[k]);
    if (pairs.some((p) => has(p?.first))) {
      cols.push({
        key: `addon:${k}:1`,
        group: "Dịch vụ thêm",
        label: `${humanize(k)} (1st)`,
        get: (r) => pairValue(r.prices.addons[k], "first"),
      });
    }
    if (pairs.some((p) => has(p?.adding))) {
      cols.push({
        key: `addon:${k}:a`,
        group: "Dịch vụ thêm",
        label: `${humanize(k)} (thêm)`,
        get: (r) => pairValue(r.prices.addons[k], "adding"),
      });
    }
  });

  columns.shipping.forEach((k) => {
    const [method, zone] = splitMethodZone(k);
    const label = `${humanize(method)} · ${zone}`;
    // Chỉ giữ cột CÓ giá trong các dòng đang hiện — hệt phí mặt in / dịch vụ thêm ở trên. BE trả
    // union toàn DB, nên xưởng không bán ship (Kataprint) mà không lọc cột thì bảng vẫn hiện đủ
    // Economy → Priority Express toàn ô rỗng.
    const pairs = rows.map((r) => r.prices.shipping[k]);
    if (pairs.some((p) => has(p?.first))) {
      cols.push({
        key: `ship:${k}:1`,
        group: "Shipping",
        label: `${label} (1st)`,
        get: (r) => pairValue(r.prices.shipping[k], "first"),
      });
    }
    if (pairs.some((p) => has(p?.adding))) {
      cols.push({
        key: `ship:${k}:a`,
        group: "Shipping",
        label: `${label} (thêm)`,
        get: (r) => pairValue(r.prices.shipping[k], "adding"),
      });
    }
  });

  return cols;
}

/** Gộp cột liền nhau cùng nhóm → colspan cho hàng header trên. */
export function supplierGroupSpans(
  cols: SupplierColumn[],
): Array<{ group: string; span: number }> {
  const out: Array<{ group: string; span: number }> = [];
  for (const c of cols) {
    const last = out[out.length - 1];
    if (last && last.group === c.group) {
      last.span += 1;
    } else {
      out.push({ group: c.group, span: 1 });
    }
  }
  return out;
}
