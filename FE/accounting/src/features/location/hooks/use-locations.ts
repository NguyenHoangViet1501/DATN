import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { fetchLocations, updateLocationEuFlags } from "../api/location-api";
import type { TagEuFlag } from "../schemas/location-schema";

/** §2.8: server state qua TanStack Query. Master data ít đổi → staleTime 5 phút. */
export function useLocations() {
  return useQuery({
    queryKey: ["locations"],
    queryFn: fetchLocations,
    staleTime: 5 * 60 * 1000,
  });
}

/** Lưu cờ EU theo tag → invalidate ["locations"] để bảng tải lại dữ liệu mới. */
export function useUpdateLocationEuFlags() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (items: TagEuFlag[]) => updateLocationEuFlags(items),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["locations"] });
    },
  });
}
