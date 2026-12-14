// Sends a content-free push when (a) a message is inserted (to the other person in the room) or
// (b) a chat request is created (to the person asked). Triggered by Supabase Database Webhooks on
// INSERT into public.messages and public.chat_requests. No message text ever goes into the payload.
//
// Kept free of Deno globals so it can be unit-tested under Node (see handler.test.mjs).

export interface Env {
  SUPABASE_URL: string;
  SUPABASE_SERVICE_ROLE_KEY: string;
  WEBHOOK_SECRET: string;
  FIREBASE_SERVICE_ACCOUNT: string; // the service-account JSON, as a string
}

export interface Deps {
  env: Env;
  fetch: typeof fetch;
  nowSeconds: () => number;
}

interface ServiceAccount {
  project_id: string;
  client_email: string;
  private_key: string;
}

const enc = new TextEncoder();

function b64url(data: ArrayBuffer | Uint8Array | string): string {
  const bytes = typeof data === "string" ? enc.encode(data) : new Uint8Array(data);
  let bin = "";
  for (const b of bytes) bin += String.fromCharCode(b);
  return btoa(bin).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function pemToDer(pem: string): ArrayBuffer {
  const body = pem.replace(/-----[A-Z ]+-----/g, "").replace(/\s+/g, "");
  const bin = atob(body);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out.buffer;
}

/** Constant-time string compare so the webhook secret can't be guessed by timing. */
export function safeEqual(a: string, b: string): boolean {
  const x = enc.encode(a);
  const y = enc.encode(b);
  let diff = x.length ^ y.length;
  const n = Math.max(x.length, y.length);
  for (let i = 0; i < n; i++) diff |= (x[i] ?? 0) ^ (y[i] ?? 0);
  return diff === 0;
}

let cachedToken: { value: string; expiresAt: number } | null = null;

async function getAccessToken(deps: Deps, sa: ServiceAccount): Promise<string> {
  const now = deps.nowSeconds();
  if (cachedToken && cachedToken.expiresAt - 60 > now) return cachedToken.value;

  const header = b64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claims = b64url(JSON.stringify({
    iss: sa.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600,
  }));
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToDer(sa.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sig = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, enc.encode(`${header}.${claims}`));
  const jwt = `${header}.${claims}.${b64url(sig)}`;

  const res = await deps.fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "content-type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: jwt,
    }),
  });
  if (!res.ok) throw new Error(`google token exchange failed: ${res.status}`);
  const json = await res.json();
  cachedToken = { value: json.access_token, expiresAt: now + (json.expires_in ?? 3600) };
  return cachedToken.value;
}

export function resetTokenCache() {
  cachedToken = null;
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json" } });
}

export function createHandler(deps: Deps) {
  const { env } = deps;
  const rest = (path: string, init: RequestInit = {}) =>
    deps.fetch(`${env.SUPABASE_URL}/rest/v1/${path}`, {
      ...init,
      headers: {
        apikey: env.SUPABASE_SERVICE_ROLE_KEY,
        authorization: `Bearer ${env.SUPABASE_SERVICE_ROLE_KEY}`,
        "content-type": "application/json",
        ...(init.headers ?? {}),
      },
    });

  return async (req: Request): Promise<Response> => {
    if (req.method !== "POST") return json({ error: "method_not_allowed" }, 405);
    if (!safeEqual(req.headers.get("x-webhook-secret") ?? "", env.WEBHOOK_SECRET)) {
      return json({ error: "unauthorized" }, 401);
    }

    let payload: any;
    try {
      payload = await req.json();
    } catch {
      return json({ error: "bad_json" }, 400);
    }
    if (payload?.type !== "INSERT" || !payload?.record) return json({ skipped: "not_an_insert" });

    const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
    let recipientIds: string[];
    let data: Record<string, string>;
    let collapseKey: string;

    if (payload.table === "messages") {
      const roomId: string = payload.record.room_id;
      const senderId: string = payload.record.sender_id;
      if (!uuid.test(roomId ?? "") || !uuid.test(senderId ?? "")) return json({ error: "bad_record" }, 400);

      // recipients = every other member of the room (one person in a direct chat, many in a group)
      const mRes = await rest(`room_members?room_id=eq.${roomId}&user_id=neq.${senderId}&select=user_id`);
      if (!mRes.ok) return json({ error: "members_lookup_failed" }, 500);
      const recipients: { user_id: string }[] = await mRes.json();
      if (recipients.length === 0) return json({ skipped: "no_recipient" });
      recipientIds = recipients.map((r) => r.user_id).filter((id) => uuid.test(id));
      // room_id is an opaque id, not content: it lets the phone honour per-chat mute and open the right chat.
      data = { type: "new_message", room_id: roomId };
      collapseKey = `msg_${roomId}`;
    } else if (payload.table === "chat_requests") {
      if (payload.record.status !== "pending") return json({ skipped: "not_pending" });
      const to: string = payload.record.to_user;
      if (!uuid.test(to ?? "")) return json({ error: "bad_record" }, 400);
      recipientIds = [to];
      data = { type: "chat_request" };
      collapseKey = "chat_request";
    } else {
      return json({ skipped: "unsupported_table" });
    }

    const tRes = await rest(`device_tokens?user_id=in.(${recipientIds.join(",")})&select=token`);
    if (!tRes.ok) return json({ error: "token_lookup_failed" }, 500);
    const tokens: { token: string }[] = await tRes.json();
    if (tokens.length === 0) return json({ skipped: "recipient_has_no_token" });

    let sa: ServiceAccount;
    try {
      sa = JSON.parse(env.FIREBASE_SERVICE_ACCOUNT);
    } catch {
      return json({ error: "bad_service_account_secret" }, 500);
    }

    const access = await getAccessToken(deps, sa);
    const results: Record<string, string> = {};
    for (const { token } of tokens) {
      const res = await deps.fetch(`https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`, {
        method: "POST",
        headers: { authorization: `Bearer ${access}`, "content-type": "application/json" },
        body: JSON.stringify({
          message: {
            token,
            // data-only: the app builds the notification text itself, from what it has downloaded
            data,
            android: { priority: "HIGH", collapse_key: collapseKey, ttl: "86400s" },
          },
        }),
      });
      if (res.ok) {
        results[token.slice(0, 6)] = "sent";
      } else {
        const body = await res.text();
        // Dead token (app uninstalled / token rotated): forget it.
        if (res.status === 404 || body.includes("UNREGISTERED") || body.includes("INVALID_ARGUMENT")) {
          await rest(`device_tokens?token=eq.${encodeURIComponent(token)}`, { method: "DELETE" });
          results[token.slice(0, 6)] = "removed_dead_token";
        } else {
          results[token.slice(0, 6)] = `fcm_error_${res.status}`;
        }
      }
    }
    return json({ ok: true, results });
  };
}
