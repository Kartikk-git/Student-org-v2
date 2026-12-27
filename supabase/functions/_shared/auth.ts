import { createClient, type SupabaseClient } from "npm:@supabase/supabase-js@2";

export type AppUser = {
  id: string;
  role: "STUDENT" | "TEACHER" | "ADMIN";
  active: boolean;
  status: "ACTIVE" | "PENDING" | "REJECTED" | "DISABLED";
  name: string;
  email: string;
};

export type AuthUser = {
  id: string;
  email: string | null;
};

export class HttpError extends Error {
  status: number;
  code: string;

  constructor(status: number, code: string, message?: string) {
    super(message ?? code);
    this.name = "HttpError";
    this.status = status;
    this.code = code;
  }
}

/**
 * Server-only Supabase client using the injected project URL and secret key.
 * New projects inject SUPABASE_SECRET_KEYS as a JSON dictionary of named
 * secret keys; legacy projects provide SUPABASE_SERVICE_ROLE_KEY instead.
 * Never log, return or ship this client/key to the Android app.
 */
export function serviceClient(): SupabaseClient {
  const url = Deno.env.get("SUPABASE_URL");
  if (!url) throw new Error("SUPABASE_URL is not configured");

  const rawKeys = Deno.env.get("SUPABASE_SECRET_KEYS");
  let secretKeys: Record<string, string> = {};
  if (rawKeys) {
    try {
      const parsed = JSON.parse(rawKeys);
      if (parsed && typeof parsed === "object" && !Array.isArray(parsed)) {
        secretKeys = parsed as Record<string, string>;
      }
    } catch {
      throw new Error("SUPABASE_SECRET_KEYS is not valid JSON");
    }
  }

  const secretKey = secretKeys.default ?? Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!secretKey) throw new Error("Supabase server secret key is not configured");

  return createClient(url, secretKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
}

function bearerToken(req: Request): string {
  const header = req.headers.get("Authorization") ?? "";
  return header.startsWith("Bearer ") ? header.slice(7).trim() : "";
}

/**
 * Verifies the caller's Supabase Auth JWT and returns the Auth user. Used only
 * where an account row is intentionally not active yet (student registration).
 * The returned id/email come from Auth, never from the request body.
 */
export async function requireAuthUser(req: Request, admin: SupabaseClient): Promise<AuthUser> {
  const token = bearerToken(req);
  if (!token) {
    throw new HttpError(401, "UNAUTHENTICATED", "Your session has ended. Please sign in again.");
  }

  const { data, error } = await admin.auth.getUser(token);
  if (error || !data.user) {
    throw new HttpError(401, "UNAUTHENTICATED", "Your session has ended. Please sign in again.");
  }

  return { id: data.user.id, email: data.user.email ?? null };
}

/**
 * Verifies the caller's JWT and requires an ACTIVE public.users row with an
 * allowed role. A valid JWT alone is never enough for staff actions.
 */
export async function requireActiveUser(
  req: Request,
  admin: SupabaseClient,
  roles?: AppUser["role"][],
): Promise<AppUser> {
  const authUser = await requireAuthUser(req, admin);

  const { data: appUser, error: userError } = await admin
    .from("users")
    .select("id, role, active, status, name, email")
    .eq("id", authUser.id)
    .single();

  if (userError || !appUser) {
    throw new HttpError(403, "NO_APP_ACCOUNT", "No ClassNest account record was found for this sign-in.");
  }
  if (!appUser.active || appUser.status !== "ACTIVE") {
    throw new HttpError(403, "ACCOUNT_NOT_ACTIVE", "This account is not active.");
  }
  if (roles && !roles.includes(appUser.role as AppUser["role"])) {
    throw new HttpError(403, "FORBIDDEN", "Your account isn't allowed to do that.");
  }

  return appUser as AppUser;
}
