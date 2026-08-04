/**
 * Handbook §2.9: API client tập trung — KHÔNG gọi fetch rải rác.
 * - Validate response bằng Zod (truyền `schema`).
 * - Timeout bằng AbortSignal.
 * - Error → ném ApiError (component handle 4 state idle/loading/success/error).
 * - Auth token gắn qua 1 chỗ (setAuthToken) thay vì rải rác.
 */

const BASE_URL = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";
const DEFAULT_TIMEOUT_MS = 10_000;

export class ApiError extends Error {
  constructor(
    public readonly status: number,
    message: string,
    public readonly body?: unknown,
  ) {
    super(message);
    this.name = "ApiError";
  }
}

/** Bất kỳ Zod schema nào cũng thoả interface này (kể cả schema có transform). */
interface Parser<T> {
  parse: (data: unknown) => T;
}

interface RequestOptions<T> extends Omit<RequestInit, "body"> {
  schema?: Parser<T>;
  body?: unknown;
  timeoutMs?: number;
}

let authTokenProvider: () => string | null = () => null;

/** Đăng ký nguồn lấy auth token (gọi ở provider sau khi login). */
export function setAuthTokenProvider(provider: () => string | null): void {
  authTokenProvider = provider;
}

export async function apiFetch<T>(path: string, options: RequestOptions<T> = {}): Promise<T> {
  const { schema, body, timeoutMs = DEFAULT_TIMEOUT_MS, headers, ...rest } = options;

  const token = authTokenProvider();
  const isFormData = body instanceof FormData;
  const res = await fetch(`${BASE_URL}${path}`, {
    ...rest,
    headers: {
      // FormData: để browser tự set Content-Type kèm boundary
      ...(isFormData ? {} : { "Content-Type": "application/json" }),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...headers,
    },
    // Chỉ set body khi có (exactOptionalPropertyTypes không cho body: undefined)
    ...(body === undefined ? {} : { body: isFormData ? (body as FormData) : JSON.stringify(body) }),
    signal: AbortSignal.timeout(timeoutMs),
  });

  if (!res.ok) {
    let errBody: unknown;
    try {
      errBody = await res.json();
    } catch {
      errBody = null;
    }
    throw new ApiError(res.status, `Request ${path} failed with ${res.status}`, errBody);
  }

  if (res.status === 204) {
    return undefined as T;
  }

  const json: unknown = await res.json();
  return schema ? schema.parse(json) : (json as T);
}

/**
 * Tải file nhị phân (CSV/xlsx…) kèm auth — trả Blob, KHÔNG parse JSON. Dùng cho export.
 * Timeout dài hơn mặc định vì export có thể nhiều dòng.
 */
export interface DownloadResult {
  blob: Blob;
  /** Tên file từ Content-Disposition của server; null nếu không đọc được (vd cross-origin chưa expose header). */
  filename: string | null;
}

export async function apiDownload(path: string, timeoutMs = 30_000): Promise<DownloadResult> {
  const token = authTokenProvider();
  const res = await fetch(`${BASE_URL}${path}`, {
    headers: { ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    signal: AbortSignal.timeout(timeoutMs),
  });
  if (!res.ok) {
    throw new ApiError(res.status, `Download ${path} failed with ${res.status}`);
  }
  return {
    blob: await res.blob(),
    filename: parseContentDispositionFilename(res.headers.get("content-disposition")),
  };
}

/** Rút tên file từ header Content-Disposition (ưu tiên filename*=UTF-8'' rồi filename="..."). */
function parseContentDispositionFilename(header: string | null): string | null {
  if (!header) {
    return null;
  }
  const star = /filename\*=(?:UTF-8'')?([^;]+)/i.exec(header);
  if (star?.[1]) {
    try {
      return decodeURIComponent(star[1].replace(/^"|"$/g, "").trim());
    } catch {
      // Giá trị không decode được → thử filename thường bên dưới.
    }
  }
  const plain = /filename="?([^";]+)"?/i.exec(header);
  return plain?.[1]?.trim() ?? null;
}
