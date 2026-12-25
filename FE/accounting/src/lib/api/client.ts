/**
 * Handbook §2.9: API client tập trung — KHÔNG gọi fetch rải rác.
 * - Validate response bằng Zod (truyền `schema`).
 * - Timeout bằng AbortSignal.
 * - Error → ném ApiError (component handle 4 state idle/loading/success/error).
 * - Auth token gắn qua 1 chỗ (setAuthToken) thay vì rải rác.
 */

// Mặc định rỗng = gọi same-origin /api/... rồi Next rewrite sang BE (next.config.ts), không cần CORS.
// Mặc định localhost sẽ làm bản deploy quên khai báo biến gọi nhầm vào máy của người dùng.
const BASE_URL = process.env.NEXT_PUBLIC_API_URL ?? "";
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

/**
 * Hàm làm mới access token. Trả true nếu đã có token mới, false nếu phiên hết hạn hẳn.
 *
 * Đăng ký từ ngoài (AuthBridge) thay vì import thẳng auth-api ở đây: client.ts là tầng thấp nhất,
 * để nó import ngược lên feature sẽ tạo vòng phụ thuộc client → auth-api → client.
 */
let authRefreshHandler: (() => Promise<boolean>) | null = null;

export function setAuthRefreshHandler(handler: (() => Promise<boolean>) | null): void {
  authRefreshHandler = handler;
}

/**
 * Một lần refresh dùng chung cho mọi request đang chờ.
 *
 * Trang dashboard bắn nhiều request song song; access token hết hạn thì TẤT CẢ cùng nhận 401. Không
 * gộp lại thì mỗi request gọi refresh một lần, mà refresh token xoay vòng (dùng một lần) nên request
 * đầu đổi token xong sẽ làm mọi lời gọi sau thất bại và đá người dùng ra ngoài oan.
 */
let refreshInFlight: Promise<boolean> | null = null;

function refreshOnce(): Promise<boolean> {
  if (!authRefreshHandler) {
    return Promise.resolve(false);
  }
  refreshInFlight ??= authRefreshHandler().finally(() => {
    refreshInFlight = null;
  });
  return refreshInFlight;
}

/** Các endpoint KHÔNG được thử refresh: 401 ở đây nghĩa là sai mật khẩu / phiên đã chết thật. */
function isAuthEndpoint(path: string): boolean {
  return (
    path.startsWith("/api/v1/auth/login") ||
    path.startsWith("/api/v1/auth/refresh") ||
    path.startsWith("/api/v1/auth/logout")
  );
}

export async function apiFetch<T>(path: string, options: RequestOptions<T> = {}): Promise<T> {
  // `schema` là tuỳ chọn của riêng apiFetch (không phải của fetch) → tách ra ngay tại đây, phần
  // còn lại truyền thẳng cho fetch.
  const { schema, ...init } = options;

  const res = await sendRequest(path, init);

  if (res.status === 401 && !isAuthEndpoint(path) && (await refreshOnce())) {
    // Thử lại đúng MỘT lần với token mới. 401 lần nữa là phiên hỏng thật, để lỗi nổi lên trên.
    return readResponse(path, await sendRequest(path, init), schema);
  }

  return readResponse(path, res, schema);
}

type FetchOptions = Omit<RequestOptions<unknown>, "schema">;

async function sendRequest(path: string, options: FetchOptions): Promise<Response> {
  const { body, timeoutMs = DEFAULT_TIMEOUT_MS, headers, ...rest } = options;

  const token = authTokenProvider();
  const isFormData = body instanceof FormData;
  return fetch(`${BASE_URL}${path}`, {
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
}

async function readResponse<T>(
  path: string,
  res: Response,
  schema: Parser<T> | undefined,
): Promise<T> {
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
