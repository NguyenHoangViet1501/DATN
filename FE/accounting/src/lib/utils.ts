/** Format tiền tệ USD 2 chữ số thập phân (đồng bộ quy ước tiền §1.8 phía BE). */
export function formatCurrency(amount: number, currency = "USD"): string {
  return new Intl.NumberFormat("en-US", {
    style: "currency",
    currency,
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(amount);
}
