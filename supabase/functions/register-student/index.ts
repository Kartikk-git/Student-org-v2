import { HttpError, requireAuthUser, serviceClient } from "../_shared/auth.ts";
import { hasRpcCode, isSchemaMissingError } from "../_shared/rpc.ts";
import {
  handleError,
  isUuid,
  jsonResponse,
  methodNotAllowed,
  normalizeEmail,
  optionalTrimmed,
  readJsonObject,
} from "../_shared/response.ts";

const admin = serviceClient();

function normalizeName(value: unknown): string {
  if (typeof value !== "string") {
    throw new HttpError(400, "INVALID_NAME", "Enter your full name.");
  }
  const name = value.trim().replace(/\s+/g, " ");
  if (name.length < 2 || name.length > 120) {
    throw new HttpError(400, "INVALID_NAME", "Enter your full name.");
  }
  return name;
}

function optionalUuid(value: unknown, code: string, message: string): string | null {
  const raw = optionalTrimmed(value);
  if (raw === null) return null;
  if (!isUuid(raw)) throw new HttpError(400, code, message);
  return raw;
}

function optionalLimited(value: unknown, max: number, code: string, message: string): string | null {
  const raw = optionalTrimmed(value);
  if (raw === null) return null;
  if (raw.length > max) throw new HttpError(400, code, message);
  return raw;
}

/**
 * POST /functions/v1/register-student
 * Body: { name, phone?, desired_programme_id?, desired_term_id?, desired_roll_number? }
 *
 * The caller must present the Supabase Auth JWT created by sign-up. Email is
 * taken from the verified Auth user, never from the request body. The RPC
 * creates the PENDING student row and registration request atomically.
 */
Deno.serve(async (req) => {
  if (req.method !== "POST") return methodNotAllowed();

  try {
    const authUser = await requireAuthUser(req, admin);
    const body = await readJsonObject(req);

    const name = normalizeName(body.name);
    const email = normalizeEmail(authUser.email);
    if (email === null) {
      throw new HttpError(400, "INVALID_EMAIL", "That email address doesn't look right.");
    }

    const phone = optionalLimited(
      body.phone,
      32,
      "INVALID_PHONE",
      "That phone number doesn't look right.",
    );
    const rollNumber = optionalLimited(
      body.desired_roll_number ?? body.roll_number,
      40,
      "INVALID_ROLL_NUMBER",
      "That roll number doesn't look right.",
    );
    const programmeId = optionalUuid(
      body.desired_programme_id,
      "INVALID_PROGRAMME",
      "That programme choice isn't valid.",
    );
    const termId = optionalUuid(
      body.desired_term_id,
      "INVALID_TERM",
      "That semester or class choice isn't valid.",
    );

    const { data, error } = await admin.rpc("register_student_account", {
      p_user_id: authUser.id,
      p_name: name,
      p_email: email,
      p_phone: phone,
      p_desired_programme_id: programmeId,
      p_desired_term_id: termId,
      p_desired_roll_number: rollNumber,
    });

    if (error) {
      if (isSchemaMissingError(error)) {
        throw new HttpError(
          500,
          "DATABASE_NOT_INITIALIZED",
          "ClassNest's database isn't initialized yet. Contact the administrator.",
        );
      }
      if (hasRpcCode(error, "account_exists") || hasRpcCode(error, "email_taken")) {
        throw new HttpError(
          409,
          "ACCOUNT_EXISTS",
          "An account with this email already exists. Sign in instead.",
        );
      }
      if (hasRpcCode(error, "account_disabled")) {
        throw new HttpError(
          403,
          "ACCOUNT_DISABLED",
          "This account is unavailable. Contact the administration office.",
        );
      }
      if (hasRpcCode(error, "invalid_name")) {
        throw new HttpError(400, "INVALID_NAME", "Enter your full name.");
      }
      if (hasRpcCode(error, "invalid_email")) {
        throw new HttpError(400, "INVALID_EMAIL", "That email address doesn't look right.");
      }
      if (hasRpcCode(error, "invalid_phone")) {
        throw new HttpError(400, "INVALID_PHONE", "That phone number doesn't look right.");
      }
      if (hasRpcCode(error, "invalid_roll_number")) {
        throw new HttpError(400, "INVALID_ROLL_NUMBER", "That roll number doesn't look right.");
      }
      if (hasRpcCode(error, "unauthenticated")) {
        throw new HttpError(401, "UNAUTHENTICATED", "Your session has ended. Please sign in again.");
      }
      throw new HttpError(
        500,
        "REGISTRATION_FAILED",
        "Registration couldn't be completed. Please try again.",
      );
    }

    return jsonResponse(data ?? { ok: true, status: "PENDING" }, 201);
  } catch (error) {
    return handleError("register-student", error);
  }
});
