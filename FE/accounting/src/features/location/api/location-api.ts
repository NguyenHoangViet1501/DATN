import { apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import { locationListSchema, type Location } from "../schemas/location-schema";

const envelope = apiEnvelope(locationListSchema);

/** GET /api/v1/locations — location có tag, sắp theo tag → name (gom nhóm xưởng). */
export async function fetchLocations(): Promise<Location[]> {
  const res = await apiFetch("/api/v1/locations", { schema: envelope });
  return res.data ?? [];
}
