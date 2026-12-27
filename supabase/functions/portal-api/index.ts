import { HttpError, requireActiveUser, serviceClient } from "../_shared/auth.ts";
import { hasRpcCode, isSchemaMissingError } from "../_shared/rpc.ts";
import {
  handleError,
  jsonResponse,
  methodNotAllowed,
  readJsonObject,
} from "../_shared/response.ts";

const admin = serviceClient();

/**
 * Single authenticated write gateway for the institution platform.
 *
 * POST /functions/v1/portal-api
 * Authorization: Bearer <user access token>
 * Body: { "module": "academics" | "notes" | "study" | "people" | "attendance"
 *                 | "staff" | "fees" | "communications",
 *         "payload": { "op": "<operation>", ... } }
 *
 * The Edge Function only verifies the caller's active app account and forwards
 * to the security-definer `api_*` RPC. Every role/permission/validation check
 * lives inside that SQL transaction; the secret key never leaves the server.
 */
const MODULE_RPCS: Record<string, string> = {
  academics: "api_academics",
  notes: "api_notes",
  study: "api_study",
  people: "api_people",
  attendance: "api_attendance",
  staff: "api_staff",
  fees: "api_fees",
  communications: "api_communications",
};

type ErrorRule = { codes: string[]; status: number; error: string; message: string };

const RULES: ErrorRule[] = [
  { codes: ["forbidden"], status: 403, error: "FORBIDDEN", message: "Your account isn't allowed to do that." },
  { codes: ["not_found", "record_not_found"], status: 404, error: "NOT_FOUND", message: "That record no longer exists." },
  { codes: ["student_not_found", "recipient_not_found", "leave_type_not_found", "reference_not_found", "concession_not_found"], status: 404, error: "NOT_FOUND", message: "That person or record couldn't be found." },
  { codes: ["not_enrolled"], status: 409, error: "NOT_ENROLLED", message: "That student isn't enrolled in this class." },
  { codes: ["duplicate_entry", "already_exists", "account_exists"], status: 409, error: "DUPLICATE", message: "That entry already exists." },
  { codes: ["reference_missing"], status: 409, error: "REFERENCE_MISSING", message: "A linked record is missing. Refresh and try again." },
  { codes: ["cannot_modify_self", "cannot_approve_own", "cannot_share_self"], status: 409, error: "FORBIDDEN", message: "You can't do that to your own account." },
  { codes: ["not_pending"], status: 409, error: "NOT_PENDING", message: "That item has already been decided." },
  { codes: ["already_resolved"], status: 409, error: "ALREADY_RESOLVED", message: "That case was already resolved." },
  { codes: ["not_finalized"], status: 409, error: "NOT_FINALIZED", message: "Finalise the session before correcting it." },
  { codes: ["session_closed"], status: 409, error: "SESSION_CLOSED", message: "This attendance session has already closed." },
  { codes: ["qr_expired"], status: 410, error: "QR_EXPIRED", message: "That QR code expired. Scan the current code on the teacher's screen." },
  { codes: ["invalid_qr"], status: 400, error: "INVALID_QR", message: "That isn't a ClassNest attendance QR code." },
  { codes: ["not_your_class"], status: 403, error: "NOT_YOUR_CLASS", message: "That attendance session isn't for your class." },
  { codes: ["device_mismatch"], status: 409, error: "DEVICE_MISMATCH", message: "Attendance must be marked from your registered phone. Ask the admin to reset your device." },
  { codes: ["rate_limited"], status: 429, error: "RATE_LIMITED", message: "Too many attempts. Wait a moment and try again." },
  { codes: ["session_closed", "poll_closed"], status: 409, error: "CLOSED", message: "That has already closed." },
  { codes: ["poll_not_open"], status: 409, error: "POLL_NOT_OPEN", message: "That poll isn't open right now." },
  { codes: ["already_responded", "already_recorded", "already_marked", "already_pending"], status: 409, error: "ALREADY_DONE", message: "That was already recorded." },
  { codes: ["not_in_audience"], status: 403, error: "NOT_IN_AUDIENCE", message: "That poll wasn't sent to you." },
  { codes: ["no_active_session"], status: 409, error: "NO_ACTIVE_SESSION", message: "There's no study session running." },
  { codes: ["outside_timetable"], status: 409, error: "OUTSIDE_TIMETABLE", message: "There's no timetable slot for this subject right now." },
  { codes: ["holiday"], status: 409, error: "HOLIDAY", message: "That date is marked as a holiday." },
  { codes: ["structure_immutable"], status: 409, error: "STRUCTURE_IMMUTABLE", message: "Active fee structures can't be edited. Create a new version instead." },
  { codes: ["structure_archived", "structure_not_active"], status: 409, error: "STRUCTURE_UNAVAILABLE", message: "That fee structure isn't active." },
  { codes: ["exceeds_balance"], status: 400, error: "EXCEEDS_BALANCE", message: "The amount is more than the outstanding balance." },
  { codes: ["exceeds_paid"], status: 400, error: "EXCEEDS_PAID", message: "The amount is more than what was paid." },
  { codes: ["invoice_closed", "invoice_cancelled", "cannot_cancel_paid"], status: 409, error: "INVOICE_CLOSED", message: "That invoice can't be changed." },
  { codes: ["no_payment_link"], status: 409, error: "NO_PAYMENT_LINK", message: "No payment link is set on that invoice." },
  { codes: ["insufficient_balance"], status: 400, error: "INSUFFICIENT_BALANCE", message: "Not enough leave balance for that request." },
  { codes: ["leave_overlap"], status: 409, error: "LEAVE_OVERLAP", message: "You already have a leave request for those dates." },
  { codes: ["document_required"], status: 400, error: "DOCUMENT_REQUIRED", message: "Attach a supporting document for this leave type." },
  { codes: ["no_working_days"], status: 400, error: "NO_WORKING_DAYS", message: "Those dates contain no working days." },
  { codes: ["already_punched_in"], status: 409, error: "ALREADY_PUNCHED_IN", message: "You're already punched in." },
  { codes: ["not_punched_in"], status: 409, error: "NOT_PUNCHED_IN", message: "Punch in first." },
  { codes: ["invalid_link"], status: 400, error: "INVALID_LINK", message: "Payment links must start with https:// and be a valid URL." },
  { codes: ["invalid_email"], status: 400, error: "INVALID_EMAIL", message: "That email address doesn't look right." },
  { codes: ["invalid_amount"], status: 400, error: "INVALID_AMOUNT", message: "Enter a valid amount." },
  { codes: ["invalid_date", "invalid_time", "invalid_range", "future_session", "invalid_window", "closes_in_past"], status: 400, error: "INVALID_DATE", message: "Check the dates and times you entered." },
  { codes: ["invalid_duration"], status: 400, error: "INVALID_DURATION", message: "Manual study sessions must be between 1 minute and 24 hours." },
  { codes: ["invalid_title", "invalid_body", "invalid_name", "invalid_code", "invalid_question", "invalid_description"], status: 400, error: "INVALID_INPUT", message: "Check the text you entered." },
  { codes: ["invalid_options", "select_option", "single_choice_only", "invalid_option"], status: 400, error: "INVALID_OPTIONS", message: "Choose valid poll options." },
  { codes: ["invalid_attachments", "invalid_audience", "invalid_items", "invalid_category", "invalid_percent", "invalid_label", "invalid_action", "invalid_status", "invalid_resolution", "invalid_kind", "invalid_decision", "invalid_type", "invalid_method", "invalid_mode", "invalid_source", "invalid_phone", "invalid_expiry"], status: 400, error: "INVALID_INPUT", message: "Check the details you entered." },
  { codes: ["reason_required", "note_too_long", "message_too_long", "reference_required", "reference_too_long", "idempotency_key_required", "request_id_required", "items_required", "target_required", "time_required", "invalid_roll_number"], status: 400, error: "INVALID_INPUT", message: "Check the required details." },
  { codes: ["active_year_required", "year_not_active", "offering_inactive"], status: 409, error: "ACADEMIC_YEAR", message: "Set up and activate an academic year first." },
];

function mapRpcError(error: unknown): HttpError {
  if (isSchemaMissingError(error as never)) {
    return new HttpError(500, "DATABASE_NOT_INITIALIZED", "ClassNest's database isn't initialized yet. Contact the administrator.");
  }
  for (const rule of RULES) {
    for (const code of rule.codes) {
      if (hasRpcCode(error as never, code)) {
        return new HttpError(rule.status, rule.error, rule.message);
      }
    }
  }
  return new HttpError(500, "PORTAL_REQUEST_FAILED", "Something went wrong. Please try again.");
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return methodNotAllowed();

  try {
    const actor = await requireActiveUser(req, admin);
    const body = await readJsonObject(req);

    const moduleName = typeof body.module === "string" ? body.module.trim().toLowerCase() : "";
    const rpc = MODULE_RPCS[moduleName];
    if (!rpc) throw new HttpError(400, "UNKNOWN_MODULE", "That module isn't available.");

    const payload = body.payload;
    if (!payload || typeof payload !== "object" || Array.isArray(payload)) {
      throw new HttpError(400, "INVALID_PAYLOAD", "Request payload must be an object.");
    }
    const op = (payload as Record<string, unknown>).op;
    if (typeof op !== "string" || op.trim().length === 0 || op.length > 64) {
      throw new HttpError(400, "INVALID_PAYLOAD", "An operation name is required.");
    }
    if (JSON.stringify(payload).length > 200_000) {
      throw new HttpError(413, "PAYLOAD_TOO_LARGE", "That request is too large.");
    }

    const { data, error } = await admin.rpc(rpc, {
      p_actor_id: actor.id,
      p_payload: payload,
    });

    if (error) throw mapRpcError(error);
    return jsonResponse(data ?? { ok: true });
  } catch (error) {
    return handleError("portal-api", error);
  }
});
