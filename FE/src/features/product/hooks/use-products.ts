import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { fetchProducts, importProducts } from "../api/product-api";

/** Handbook §2.8: server state qua TanStack Query (KHÔNG useEffect + useState). */
export function useProducts(page = 0, size = 20) {
  return useQuery({
    queryKey: ["products", page, size],
    queryFn: () => fetchProducts({ page, size }),
  });
}

/** Mutation import file CSV/XLSX → invalidate cache product để refetch. */
export function useImportProducts() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (file: File) => importProducts(file),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["products"] });
    },
  });
}
