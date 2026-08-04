import { describe, expect, it } from "vitest";
import { z } from "zod";
import { apiEnvelope } from "./envelope";

describe("apiEnvelope", () => {
  it("should accept valid payload with data present", () => {
    const schema = apiEnvelope(z.string());
    const result = schema.safeParse({
      success: true,
      code: "SUCCESS",
      message: "Thành công",
      data: "test-data",
    });
    expect(result.success).toBe(true);
  });

  it("should accept payload when data is null", () => {
    const schema = apiEnvelope(z.string());
    const result = schema.safeParse({
      success: true,
      code: "SUCCESS",
      message: "Thành công",
      data: null,
    });
    expect(result.success).toBe(true);
  });

  it("should accept payload when data key is missing (undefined)", () => {
    const schema = apiEnvelope(z.string());
    const result = schema.safeParse({
      success: true,
      code: "SUCCESS",
      message: "Thành công",
    });
    expect(result.success).toBe(true);
  });
});
