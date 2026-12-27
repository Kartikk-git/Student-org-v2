import { HttpError, requireActiveUser, serviceClient } from "../_shared/auth.ts";
import { hasRpcCode, isSchemaMissingError } from "../_shared/rpc.ts";
import {
  handleError,
  isUuid,
  jsonResponse,
  methodNotAllowed,
  normalizeEmail,
  optionalTrimmed,
  parseOptionalTimestamp,
  readJsonObject,
} from "../_shared/response.ts";

const admin = serviceClient();

/**
 * POST /functions/v1/raise-admission-enquiry
 * Body: {
 *   registration_user_id?, name?, email?, phone?, source?,
 *   note?, follow_up_at?
 * }
 *
 * Only an ACTIVE ADMIN may call this. When a pending registration has no
 * matching student record yet, the admin contacts the applicant (using the
 * submitted details) and raises an admission enquiry linked to that request.
 * Walk-in applicants can be recorded with source WALK_IN and no account.
 * Repeating the call while an enquiry is open returns the existing enquiry.
 */
Deno.serve(async (req) => {
  if (req.method !== "POST") return methodNotAllowed();

  try {
    const actor = await requireActiveUser(req, admin, ["ADMIN"]);
    const body = await readJsonObject(req);

    let registrationUserId: string | null = null;
    if (
      body.registration_user_id !== null &&
      body.registration_user_id !== undefined &&
      body.registration_user_id !== ""
    ) {
      if (!isUuid(body.registration_user_id)) {
        throw new HttpError(400, "INVALID_REGISTRATION_USER", "That student registration isn't valid.");
      }
      registrationUserId = body.registration_user_id;
    }

    const requestedSource = optionalTrimmed(body.source)?.toUpperCase() ??
      (registrationUserId ? "STUDENT_REGISTRATION" : "WALK_IN");
    if (requestedSource !== "STUDENT_REGISTRATION" && requestedSource !== "WALK_IN") {
      throw new HttpError(400, "INVALID_SOURCE", "Enquiry source must be STUDENT_REGISTRATION or WALK_IN.");
    }
    if (requestedSource === "STUDENT_REGISTRATION" && registrationUserId === null) {
      throw new HttpError(400, "REGISTRATION_REQUIRED", "Choose a student registration for this enquiry.");
    }

    const name = optionalTrimmed(body.name);
    if (requestedSource === "WALK_IN") {
      if (name === null || name.length < 2 || name.length > 120) {
        throw new HttpError(400, "INVALID_NAME", "Enter the applicant's full name.");
      }
    } else if (name !== null && name.length > 120) {
      throw new HttpError(400, "INVALID_NAME", "Enter the applicant's full name.");
    }

    const email = normalizeEmail(body.email);
    const phone = optionalTrimmed(body.phone);
    if (phone !== null && phone.length > 32) {
      throw new HttpError(400, "INVALID_PHONE", "That phone number doesn't look right.");
    }
    if (requestedSource === "WALK_IN" && email === null && phone === null) {
      throw new HttpError(400, "CONTACT_REQUIRED", "Add an email address or phone number for the applicant.");
    }

    const note = optionalTrimmed(body.note);
    if (note !== null && note.length > 1000) {
      throw new HttpError(400, "NOTE_TOO_LONG", "Keep the note under 1000 characters.");
    }

    const followUpAt = parseOptionalTimestamp(body.follow_up_at, "follow_up_at");

    const { data, error } = await admin.rpc("raise_admission_enquiry", {
      p_admin_id: actor.id,
      p_registration_user_id: registrationUserId,
      p_name: name,
      p_email: email,
      p_phone: phone,
      p_source: requestedSource,
      p_note: note,
      p_follow_up_at: followUpAt,
    });

    if (error) {
      if (isSchemaMissingError(error)) {
        throw new HttpError(
          500,
          "DATABASE_NOT_INITIALIZED",
          "ClassNest's database isn't initialized yet. Contact the administrator.",
        );
      }
      if (hasRpcCode(error, "forbidden")) {
        throw new HttpError(403, "FORBIDDEN", "Your account isn't allowed to raise admission enquiries.");
      }
      if (hasRpcCode(error, "not_found")) {
        throw new HttpError(404, "REGISTRATION_NOT_FOUND", "No registration was found for that account.");
      }
      if (hasRpcCode(error, "registration_closed")) {
        throw new HttpError(
          409,
          "REGISTRATION_CLOSED",
          "That registration is already decided; raise a walk-in enquiry instead.",
        );
      }
      if (hasRpcCode(error, "registration_required")) {
        throw new HttpError(400, "REGISTRATION_REQUIRED", "Choose a student registration for this enquiry.");
      }
      if (hasRpcCode(error, "contact_required")) {
        throw new HttpError(400, "CONTACT_REQUIRED", "Add an email address or phone number for the applicant.");
      }
      if (hasRpcCode(error, "invalid_name")) {
        throw new HttpError(400, "INVALID_NAME", "Enter the applicant's full name.");
      }
      if (hasRpcCode(error, "invalid_email")) {
        throw new HttpError(400, "INVALID_EMAIL", "That email address doesn't look right.");
      }
      if (hasRpcCode(error, "invalid_phone")) {
        throw new HttpError(400, "INVALID_PHONE", "That phone number doesn't look right.");
      }
      if (hasRpcCode(error, "invalid_source")) {
        throw new HttpError(400, "INVALID_SOURCE", "Enquiry source must be STUDENT_REGISTRATION or WALK_IN.");
      }
      if (hasRpcCode(error, "note_too_long")) {
        throw new HttpError(400, "NOTE_TOO_LONG", "Keep the note under 1000 characters.");
      }
      throw new HttpError(500, "ENQUIRY_FAILED", "The admission enquiry couldn't be raised. Please try again.");
    }

    const result = (data ?? { ok: true }) as Record<string, unknown>;
    return jsonResponse(result, result.already_open === true ? 200 : 201);
  } catch (error) {
    return handleError("raise-admission-enquiry", error);
  }
});
