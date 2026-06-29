import { z } from "zod";

/**
 * 1 dòng thuế suất EU (§2.9 validate Zod). Wire snake_case → camelCase. {@code rate} là phân số
 * (0.2 = 20%) — UI tự nhân 100 để hiển thị %.
 */
export const euTaxRateSchema = z
  .object({
    code: z.string(),
    country_name: z.string(),
    rate: z.number(),
  })
  .transform((r) => ({
    code: r.code,
    countryName: r.country_name,
    rate: r.rate,
  }));
export type EuTaxRate = z.infer<typeof euTaxRateSchema>;

export const euTaxRateListSchema = z.array(euTaxRateSchema);

/** 1 dòng thuế suất US theo bang. {@code rate} là phân số (0.0875 = 8.75%). */
export const usTaxRateSchema = z
  .object({
    code: z.string(),
    state_name: z.string(),
    rate: z.number(),
  })
  .transform((r) => ({
    code: r.code,
    stateName: r.state_name,
    rate: r.rate,
  }));
export type UsTaxRate = z.infer<typeof usTaxRateSchema>;

export const usTaxRateListSchema = z.array(usTaxRateSchema);
