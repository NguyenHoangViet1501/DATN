import { test, expect } from "@playwright/test";

test("trang chủ load và có heading h1", async ({ page }) => {
  await page.goto("/");
  await expect(page.getByRole("heading", { level: 1 })).toBeVisible();
});
