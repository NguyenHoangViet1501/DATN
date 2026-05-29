import { apiFetch } from "@/lib/api/client";
import { productListSchema, type ProductList } from "../schemas/product-schema";

/** GET /api/v1/products — danh sách product (paginated). */
export function fetchProducts(params: { page?: number; size?: number } = {}): Promise<ProductList> {
  const search = new URLSearchParams({
    page: String(params.page ?? 0),
    size: String(params.size ?? 20),
  });
  return apiFetch(`/api/v1/products?${search.toString()}`, {
    schema: productListSchema,
  });
}

/** POST /api/v1/products/import — upload file CSV/XLSX để import product. */
export function importProducts(file: File): Promise<void> {
  const formData = new FormData();
  formData.append("file", file);
  return apiFetch<void>("/api/v1/products/import", {
    method: "POST",
    body: formData,
  });
}
