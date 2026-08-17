import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { fetchLocations, updateLocationFlags } from "../api/location-api";
import type { TagFlags } from "../schemas/location-schema";

/** Master data ít đổi → staleTime 5 phút. */
export function useLocations() {
  return useQuery({
    queryKey: ["locations"],
    queryFn: fetchLocations,
    staleTime: 5 * 60 * 1000,
  });
}

/** Lưu cờ EU/US/UK theo tag → invalidate ["locations"] để bảng tải lại dữ liệu mới. */
export function useUpdateLocationFlags() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (items: TagFlags[]) => updateLocationFlags(items),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["locations"] });
    },
  });
}
