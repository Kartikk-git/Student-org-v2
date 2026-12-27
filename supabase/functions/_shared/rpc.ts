export type RpcErrorLike =
  | {
      code?: string | null;
      message?: string | null;
      details?: string | null;
      hint?: string | null;
    }
  | null
  | undefined;

/** Case-insensitive text from a PostgREST RPC error for safe code matching. */
export function rpcErrorText(error: RpcErrorLike): string {
  return [error?.code, error?.message, error?.details, error?.hint]
    .filter((part) => typeof part === "string" && part.length > 0)
    .join(" ")
    .toLowerCase();
}

/**
 * True when the database is missing a migration/function (for example the
 * migrations were not applied yet). The functions map this to a clear setup
 * message instead of leaking PostgREST details to the app.
 */
export function isSchemaMissingError(error: RpcErrorLike): boolean {
  const raw = rpcErrorText(error);
  return [
    "pgrst202",
    "pgrst204",
    "pgrst205",
    "42p01",
    "42883",
    "could not find the function",
    "could not find the table",
    "schema cache",
    "does not exist",
  ].some((token) => raw.includes(token));
}

/** Matches one of our `raise exception 'code'` markers in a Postgres error. */
export function hasRpcCode(error: RpcErrorLike, code: string): boolean {
  return rpcErrorText(error).includes(code.toLowerCase());
}
