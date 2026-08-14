import { describe, it, expect } from "vitest";
import { buildPriceColumns, visiblePriceRows } from "./columns";
import type { CatalogColumns, ProductGroup, ProductRow } from "../schemas/product-schema";

/** Bộ cột BE trả = union TOÀN DB (mọi xưởng) — nhiều loại mà xưởng đang lọc không dùng. */
const COLUMNS: CatalogColumns = {
  tiers: ["STARTER", "DIAMOND"],
  sideFees: ["FRONT_BACK", "SLEEVE", "CUSTOM_PACKAGING_SLIP_PACK"],
  addons: ["PRIORITY", "PROACTIVE_TRACKING", "DESIGN_FEE"],
  shipping: ["STANDARD_US"],
};

function row(prices: Partial<ProductRow["prices"]>): ProductRow {
  return {
    size: "S",
    color: "All color",
    location: "Matterhorn",
    locationId: "loc-1",
    sku: null,
    prices: { tiers: {}, sideFees: {}, addons: {}, shipping: {}, ...prices },
    applyFrom: null,
    applyTo: null,
  };
}

const keys = (cols: ReturnType<typeof buildPriceColumns>) => cols.map((c) => c.key);

describe("buildPriceColumns", () => {
  it("chỉ giữ phí in mặt CÓ giá trong tập đang xem", () => {
    const cols = buildPriceColumns(COLUMNS, [row({ sideFees: { FRONT_BACK: 4, SLEEVE: null } })]);
    expect(keys(cols)).toContain("side:FRONT_BACK");
    // SLEEVE có key nhưng giá null ("Na") → vẫn ẩn; CUSTOM_PACKAGING_SLIP_PACK của xưởng khác → ẩn.
    expect(keys(cols)).not.toContain("side:SLEEVE");
    expect(keys(cols)).not.toContain("side:CUSTOM_PACKAGING_SLIP_PACK");
  });

  it("cột (thêm) của phụ phí chỉ hiện khi thực sự có giá adding", () => {
    const cols = buildPriceColumns(COLUMNS, [
      row({
        addons: {
          PRIORITY: { first: 1.25, adding: 1.25 },
          PROACTIVE_TRACKING: { first: 0.5, adding: null },
        },
      }),
    ]);
    expect(keys(cols)).toContain("addon:PRIORITY:1");
    expect(keys(cols)).toContain("addon:PRIORITY:a");
    expect(keys(cols)).toContain("addon:PROACTIVE_TRACKING:1");
    expect(keys(cols)).not.toContain("addon:PROACTIVE_TRACKING:a");
    expect(keys(cols)).not.toContain("addon:DESIGN_FEE:1");
  });

  it("gộp mọi dòng: cột hiện nếu BẤT KỲ dòng nào có giá", () => {
    const cols = buildPriceColumns(COLUMNS, [
      row({ sideFees: { FRONT_BACK: 4 } }),
      row({ sideFees: { SLEEVE: 4 } }),
    ]);
    expect(keys(cols)).toContain("side:FRONT_BACK");
    expect(keys(cols)).toContain("side:SLEEVE");
  });

  it("tier và shipping KHÔNG bị lọc (giữ nguyên bộ cột BE trả)", () => {
    const cols = buildPriceColumns(COLUMNS, [row({})]);
    expect(keys(cols)).toEqual([
      "tier:STARTER",
      "tier:DIAMOND",
      "ship:STANDARD_US:1",
      "ship:STANDARD_US:a",
    ]);
  });
});

function group(rows: ProductRow[]): ProductGroup {
  return { shortcode: "USG5000", productName: "Unisex T-Shirt", category: "Printed Apparel", rows };
}

describe("visiblePriceRows", () => {
  it("gom cả dòng summary lẫn dòng SKU của nhóm đang bung", () => {
    const summary = row({ sideFees: { FRONT_BACK: 4 } });
    const variant = row({ sideFees: { SLEEVE: 4 } });
    expect(visiblePriceRows([group([summary])], [variant])).toEqual([summary, variant]);
  });

  it("KHÔNG ẩn cột mà chỉ dòng SKU đang bung mới có giá", () => {
    // Giá có thể khác theo màu → loại phí chỉ xuất hiện ở 1 SKU. Nếu quét thiếu dòng SKU thì cột bị
    // ẩn trong khi ô của nó lại đang hiện số → tuyệt đối không được xảy ra.
    const rows = visiblePriceRows(
      [group([row({ sideFees: { FRONT_BACK: 4 } })])],
      [row({ sideFees: { SLEEVE: 4 } })],
    );
    expect(keys(buildPriceColumns(COLUMNS, rows))).toContain("side:SLEEVE");
  });

  it("chưa bung nhóm nào (variants undefined) → chỉ dòng summary", () => {
    const summary = row({ sideFees: { FRONT_BACK: 4 } });
    expect(visiblePriceRows([group([summary])], undefined)).toEqual([summary]);
  });
});
