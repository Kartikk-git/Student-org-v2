import { HttpError } from "./auth.ts";

const COMMON_HEADERS = {
  "Cache-Control": "no-store",
};

export function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      ...COMMON_HEADERS,
      "Content-Type": "application/json; charset=utf-8",
    },
  });
}

export function errorResponse(status: number, code: string, message?: string): Response {
  return jsonResponse({ error: code, message: message ?? code }, status);
}

export function methodNotAllowed(): Response {
  return errorResponse(405, "METHOD_NOT_ALLOWED", "Use POST for this function.");
}

/** Consistent error envelope; never leaks SQL errors, stack traces or secrets. */
export function handleError(scope: string, error: unknown): Response {
  if (error instanceof HttpError) {
    return errorResponse(error.status, error.code, error.message);
  }
  console.error(`${scope} failed`, error);
  return errorResponse(500, "INTERNAL", "Something went wrong. Please try again.");
}

export async function readJsonObject(req: Request): Promise<Record<string, unknown>> {
  let parsed: unknown;
  try {
    parsed = await req.json();
  } catch {
    throw new HttpError(400, "INVALID_BODY", "Request body must be valid JSON.");
  }
  if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
    throw new HttpError(400, "INVALID_BODY", "Request body must be a JSON object.");
  }
  return parsed as Record<string, unknown>;
}

const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export function isUuid(value: unknown): value is string {
  return typeof value === "string" && UUID_PATTERN.test(value.trim());
}

export function optionalTrimmed(value: unknown): string | null {
  if (typeof value !== "string") return null;
  const trimmed = value.trim();
  return trimmed.length > 0 ? trimmed : null;
}

export function normalizeEmail(value: unknown): string | null {
  const email = optionalTrimmed(value)?.toLowerCase() ?? null;
  if (email === null) return null;
  if (email.length > 254 || !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email)) {
    throw new HttpError(400, "INVALID_EMAIL", "That email address doesn't look right.");
  }
  return email;
}

export function parseOptionalTimestamp(value: unknown, fieldName: string): string | null {
  if (value === null || value === undefined || value === "") return null;
  if (typeof value !== "string") {
    throw new HttpError(400, "INVALID_TIMESTAMP", `${fieldName} must be an ISO-8601 timestamp.`);
  }
  const parsed = Date.parse(value);
  if (!Number.isFinite(parsed)) {
    throw new HttpError(400, "INVALID_TIMESTAMP", `${fieldName} must be an ISO-8601 timestamp.`);
  }
  return new Date(parsed).toISOString();
}
