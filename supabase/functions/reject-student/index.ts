import { HttpError, requireActiveUser, serviceClient } from "../_shared/auth.ts";
import { hasRpcCode, isSchemaMissingError } from "../_shared/rpc.ts";
import {
  handleError,
  isUuid,
  jsonResponse,
  methodNotAllowed,
  optionalTrimmed,
  readJsonObject,
} from "../_shared/response.ts";

const admin = serviceClient();

/**
 * POST /functions/v1/reject-student
 * Body: { user_id, reason }
 *
 * Only an ACTIVE ADMIN may call this. The registration becomes REJECTED and
 * the student can still sign in to the gate to see the decision. A linked open
 * admission enquiry closes as REJECTED. Re-application from the app is still
 * subject to fresh administrator approval.
 */
Deno.serve(async (req) => {
  if (req.method !== "POST") return methodNotAllowed();

  try {
    const actor = await requireActiveUser(req, admin, ["ADMIN"]);
    const body = await readJsonObject(req);

    if (!isUuid(body.user_id)) {
      throw new HttpError(400, "USER_ID_REQUIRED", "Choose a student registration to reject.");
    }

    const reason = optionalTrimmed(body.reason ?? body.decision_note);
    if (reason === null || reason.length < 2) {
      throw new HttpError(400, "REASON_REQUIRED", "Give a short reason for the student.");
    }
    if (reason.length > 500) {
      throw new HttpError(400, "REASON_TOO_LONG", "Keep the reason under 500 characters.");
    }

    const { data, error } = await admin.rpc("reject_student_registration", {
      p_admin_id: actor.id,
      p_user_id: body.user_id,
      p_reason: reason,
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
        throw new HttpError(403, "FORBIDDEN", "Your account isn't allowed to reject registrations.");
      }
      if (hasRpcCode(error, "not_found")) {
        throw new HttpError(404, "REGISTRATION_NOT_FOUND", "No registration was found for that account.");
      }
      if (hasRpcCode(error, "not_a_student")) {
        throw new HttpError(409, "NOT_A_STUDENT", "Only student registrations can be rejected here.");
      }
      if (hasRpcCode(error, "not_pending")) {
        throw new HttpError(409, "REGISTRATION_NOT_PENDING", "Only a pending registration can be rejected.");
      }
      if (hasRpcCode(error, "reason_required")) {
        throw new HttpError(400, "REASON_REQUIRED", "Give a short reason for the student.");
      }
      if (hasRpcCode(error, "reason_too_long")) {
        throw new HttpError(400, "REASON_TOO_LONG", "Keep the reason under 500 characters.");
      }
      throw new HttpError(500, "REJECTION_FAILED", "Rejection couldn't be completed. Please try again.");
    }

    return jsonResponse(data ?? { ok: true, status: "REJECTED" });
  } catch (error) {
    return handleError("reject-student", error);
  }
});
