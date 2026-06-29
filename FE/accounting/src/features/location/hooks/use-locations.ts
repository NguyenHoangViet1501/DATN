import { useQuery } from "@tanstack/react-query";
import { fetchLocations } from "../api/location-api";

/** §2.8: server state qua TanStack Query. Master data ít đổi → staleTime 5 phút. */
export function useLocations() {
  return useQuery({
    queryKey: ["locations"],
    queryFn: fetchLocations,
    staleTime: 5 * 60 * 1000,
  });
}
