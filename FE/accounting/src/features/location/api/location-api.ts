import { apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import { locationListSchema, type Location, type TagEuFlag } from "../schemas/location-schema";

const envelope = apiEnvelope(locationListSchema);

/** GET /api/v1/locations — location có tag, sắp theo tag → name (gom nhóm xưởng). */
export async function fetchLocations(): Promise<Location[]> {
  const res = await apiFetch("/api/v1/locations", { schema: envelope });
  return res.data ?? [];
}

/** PATCH /api/v1/locations/eu-flags — đặt cờ EU theo tag, trả danh sách đã cập nhật. */
export async function updateLocationEuFlags(items: TagEuFlag[]): Promise<Location[]> {
  const res = await apiFetch("/api/v1/locations/eu-flags", {
    method: "PATCH",
    body: { items },
    schema: envelope,
  });
  return res.data ?? [];
}
