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
 * POST /functions/v1/approve-student
 * Body: { user_id, decision_note?, enquiry_id?, roll_number? }
 *
 * Only an ACTIVE ADMIN may call this. The service-role RPC activates the
 * PENDING student, marks the registration APPROVED, optionally converts a
 * linked admission enquiry to ADMITTED and writes the audit row atomically.
 * (Auto-populating official courses arrives with the academic tables phase.)
 */
Deno.serve(async (req) => {
  if (req.method !== "POST") return methodNotAllowed();

  try {
    const actor = await requireActiveUser(req, admin, ["ADMIN"]);
    const body = await readJsonObject(req);

    if (!isUuid(body.user_id)) {
      throw new HttpError(400, "USER_ID_REQUIRED", "Choose a student registration to approve.");
    }

    const decisionNote = optionalTrimmed(body.decision_note);
    if (decisionNote !== null && decisionNote.length > 500) {
      throw new HttpError(400, "NOTE_TOO_LONG", "Keep the decision note under 500 characters.");
    }

    let enquiryId: string | null = null;
    if (body.enquiry_id !== null && body.enquiry_id !== undefined && body.enquiry_id !== "") {
      if (!isUuid(body.enquiry_id)) {
        throw new HttpError(400, "INVALID_ENQUIRY_ID", "That admission enquiry isn't valid.");
      }
      enquiryId = body.enquiry_id;
    }

    const rollNumber = optionalTrimmed(body.roll_number ?? body.roll);
    if (rollNumber !== null && rollNumber.length > 40) {
      throw new HttpError(400, "INVALID_ROLL_NUMBER", "That roll number doesn't look right.");
    }

    const { data, error } = await admin.rpc("approve_student_registration", {
      p_admin_id: actor.id,
      p_user_id: body.user_id,
      p_decision_note: decisionNote,
      p_enquiry_id: enquiryId,
      p_roll_number: rollNumber,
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
        throw new HttpError(403, "FORBIDDEN", "Your account isn't allowed to approve registrations.");
      }
      if (hasRpcCode(error, "not_found")) {
        throw new HttpError(404, "REGISTRATION_NOT_FOUND", "No registration was found for that account.");
      }
      if (hasRpcCode(error, "not_a_student")) {
        throw new HttpError(409, "NOT_A_STUDENT", "Only student registrations can be approved here.");
      }
      if (hasRpcCode(error, "not_pending")) {
        throw new HttpError(409, "REGISTRATION_NOT_PENDING", "Only a pending registration can be approved.");
      }
      if (hasRpcCode(error, "enquiry_not_found")) {
        throw new HttpError(404, "ENQUIRY_NOT_FOUND", "That admission enquiry no longer exists.");
      }
      if (hasRpcCode(error, "enquiry_mismatch")) {
        throw new HttpError(409, "ENQUIRY_MISMATCH", "That admission enquiry belongs to a different applicant.");
      }
      if (hasRpcCode(error, "invalid_roll_number")) {
        throw new HttpError(400, "INVALID_ROLL_NUMBER", "That roll number doesn't look right.");
      }
      if (hasRpcCode(error, "note_too_long")) {
        throw new HttpError(400, "NOTE_TOO_LONG", "Keep the decision note under 500 characters.");
      }
      throw new HttpError(500, "APPROVAL_FAILED", "Approval couldn't be completed. Please try again.");
    }

    return jsonResponse(data ?? { ok: true, status: "ACTIVE" });
  } catch (error) {
    return handleError("approve-student", error);
  }
});
