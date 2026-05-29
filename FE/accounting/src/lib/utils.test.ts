import { describe, it, expect } from "vitest";
import { formatCurrency } from "./utils";

describe("formatCurrency", () => {
  it("luôn hiển thị 2 số thập phân", () => {
    expect(formatCurrency(10)).toBe("$10.00");
    expect(formatCurrency(25.5)).toBe("$25.50");
  });

  it("hỗ trợ currency khác", () => {
    expect(formatCurrency(1, "EUR")).toBe("€1.00");
  });
});
