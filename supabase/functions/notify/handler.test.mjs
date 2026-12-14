// Run: node --experimental-strip-types --test supabase/functions/notify/handler.test.mjs
// Uses a mocked fetch (no network) and a freshly generated RSA key standing in for the service account.
import test from "node:test";
import assert from "node:assert/strict";
import { generateKeyPairSync, createVerify } from "node:crypto";
import { createHandler, resetTokenCache, safeEqual } from "./handler.ts";

const ROOM = "11111111-1111-1111-1111-111111111111";
const SENDER = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
const RECIP = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
const { privateKey, publicKey } = generateKeyPairSync("rsa", { modulusLength: 2048 });
const pem = privateKey.export({ type: "pkcs8", format: "pem" });
const SA = JSON.stringify({ project_id: "demo-proj", client_email: "svc@demo-proj.iam.gserviceaccount.com", private_key: pem });

function setup({ members = [{ user_id: RECIP }], tokens = [{ token: "tok_recipient_device_0001" }], fcmStatus = 200, fcmBody = "{}" } = {}) {
  resetTokenCache();
  const calls = [];
  const fetchMock = async (url, init = {}) => {
    url = String(url);
    calls.push({ url, init });
    if (url.includes("/rest/v1/room_members")) return Response.json(members);
    if (url.includes("/rest/v1/device_tokens") && init.method === "DELETE") return new Response(null, { status: 204 });
    if (url.includes("/rest/v1/device_tokens")) return Response.json(tokens);
    if (url === "https://oauth2.googleapis.com/token") return Response.json({ access_token: "ya29.fake", expires_in: 3600 });
    if (url.includes("fcm.googleapis.com")) return new Response(fcmBody, { status: fcmStatus });
    throw new Error("unexpected url " + url);
  };
  const handler = createHandler({
    env: { SUPABASE_URL: "https://x.supabase.co", SUPABASE_SERVICE_ROLE_KEY: "svc", WEBHOOK_SECRET: "s3cret", FIREBASE_SERVICE_ACCOUNT: SA },
    fetch: fetchMock,
    nowSeconds: () => 1_800_000_000,
  });
  return { handler, calls };
}

const hook = (over = {}, headers = { "x-webhook-secret": "s3cret" }) =>
  new Request("https://fn/notify", {
    method: "POST",
    headers,
    body: JSON.stringify({ type: "INSERT", table: "messages", record: { id: "m1", room_id: ROOM, sender_id: SENDER, body: "SECRET TEXT" }, ...over }),
  });

test("rejects missing/wrong secret and non-POST", async () => {
  const { handler, calls } = setup();
  assert.equal((await handler(hook({}, {}))).status, 401);
  assert.equal((await handler(hook({}, { "x-webhook-secret": "nope" }))).status, 401);
  assert.equal((await handler(new Request("https://fn/notify"))).status, 405);
  assert.equal(calls.length, 0, "no backend calls before auth passes");
});

test("sends one generic data-only push to the OTHER member, never including message text", async () => {
  const { handler, calls } = setup();
  const res = await handler(hook());
  assert.equal(res.status, 200);
  assert.deepEqual((await res.json()).results, { tok_re: "sent" });

  const memberCall = calls.find((c) => c.url.includes("room_members"));
  assert.match(memberCall.url, new RegExp(`user_id=neq.${SENDER}`));
  assert.match(calls.find((c) => c.url.includes("device_tokens")).url, new RegExp(`user_id=in\\.\\(${RECIP}\\)`));

  const fcm = calls.find((c) => c.url.includes("fcm.googleapis.com"));
  assert.match(fcm.url, /projects\/demo-proj\/messages:send/);
  assert.equal(fcm.init.headers.authorization, "Bearer ya29.fake");
  assert.ok(!fcm.init.body.includes("SECRET TEXT"), "payload must not contain message text");
  const sent = JSON.parse(fcm.init.body).message;
  assert.equal(sent.token, "tok_recipient_device_0001");
  assert.deepEqual(sent.data, { type: "new_message", room_id: ROOM });
  assert.equal(sent.notification, undefined);
});

test("OAuth JWT is a valid RS256 signature over the right claims", async () => {
  const { handler, calls } = setup();
  await handler(hook());
  const exchange = calls.find((c) => c.url === "https://oauth2.googleapis.com/token");
  const jwt = new URLSearchParams(String(exchange.init.body)).get("assertion");
  const [h, c, s] = jwt.split(".");
  const v = createVerify("RSA-SHA256");
  v.update(`${h}.${c}`);
  assert.ok(v.verify(publicKey, Buffer.from(s, "base64url")), "signature verifies with the matching public key");
  const claims = JSON.parse(Buffer.from(c, "base64url"));
  assert.equal(claims.iss, "svc@demo-proj.iam.gserviceaccount.com");
  assert.equal(claims.scope, "https://www.googleapis.com/auth/firebase.messaging");
  assert.equal(claims.aud, "https://oauth2.googleapis.com/token");
  assert.equal(claims.exp - claims.iat, 3600);
});

test("access token is cached across invocations", async () => {
  const { handler, calls } = setup();
  await handler(hook());
  await handler(hook());
  assert.equal(calls.filter((c) => c.url === "https://oauth2.googleapis.com/token").length, 1);
});

test("dead token is deleted from the database", async () => {
  const { handler, calls } = setup({ fcmStatus: 404, fcmBody: '{"error":{"status":"NOT_FOUND","details":[{"errorCode":"UNREGISTERED"}]}}' });
  const body = await (await handler(hook())).json();
  assert.deepEqual(body.results, { tok_re: "removed_dead_token" });
  const del = calls.find((c) => c.init.method === "DELETE");
  assert.match(del.url, /device_tokens\?token=eq\.tok_recipient_device_0001/);
});

test("transient FCM error does not delete the token", async () => {
  const { handler, calls } = setup({ fcmStatus: 503, fcmBody: "unavailable" });
  assert.deepEqual((await (await handler(hook())).json()).results, { tok_re: "fcm_error_503" });
  assert.equal(calls.some((c) => c.init.method === "DELETE"), false);
});

test("skips cleanly when there is no recipient or no token", async () => {
  assert.equal((await (await setup({ members: [] }).handler(hook())).json()).skipped, "no_recipient");
  const s = setup({ tokens: [] });
  assert.equal((await (await s.handler(hook())).json()).skipped, "recipient_has_no_token");
  assert.equal(s.calls.some((c) => c.url.includes("fcm")), false);
});

test("ignores other tables/events and rejects malformed ids (no injection into the REST query)", async () => {
  const { handler, calls } = setup();
  assert.equal((await (await handler(hook({ table: "rooms" }))).json()).skipped, "unsupported_table");
  assert.equal((await (await handler(hook({ type: "DELETE" }))).json()).skipped, "not_an_insert");
  const bad = await handler(hook({ record: { room_id: "x&select=*", sender_id: SENDER } }));
  assert.equal(bad.status, 400);
  assert.equal(calls.length, 0);
});

test("safeEqual", () => {
  assert.ok(safeEqual("abc", "abc"));
  assert.ok(!safeEqual("abc", "abd"));
  assert.ok(!safeEqual("abc", "abcd"));
  assert.ok(!safeEqual("", "x"));
});

const reqHook = (record) =>
  new Request("https://fn/notify", {
    method: "POST",
    headers: { "x-webhook-secret": "s3cret" },
    body: JSON.stringify({ type: "INSERT", table: "chat_requests", record }),
  });

test("chat request: notifies the person asked, with no names or text", async () => {
  const { handler, calls } = setup();
  const res = await handler(reqHook({ id: "r1", from_user: SENDER, to_user: RECIP, status: "pending" }));
  assert.deepEqual((await res.json()).results, { tok_re: "sent" });
  assert.match(calls.find((c) => c.url.includes("device_tokens")).url, new RegExp(`user_id=in\\.\\(${RECIP}\\)`));
  assert.equal(calls.some((c) => c.url.includes("room_members")), false);
  const sent = JSON.parse(calls.find((c) => c.url.includes("fcm.googleapis.com")).init.body).message;
  assert.deepEqual(sent.data, { type: "chat_request" });
  assert.equal(sent.notification, undefined);
});

test("chat request: ignores non-pending and malformed records", async () => {
  const { handler, calls } = setup();
  assert.equal((await (await handler(reqHook({ from_user: SENDER, to_user: RECIP, status: "accepted" }))).json()).skipped, "not_pending");
  assert.equal((await handler(reqHook({ from_user: SENDER, to_user: "x&select=*", status: "pending" }))).status, 400);
  assert.equal(calls.length, 0);
});

test("group message: one push per device of EVERY other member, in one token lookup", async () => {
  const R2 = "cccccccc-cccc-cccc-cccc-cccccccccccc";
  const { handler, calls } = setup({
    members: [{ user_id: RECIP }, { user_id: R2 }],
    tokens: [{ token: "aaa111_member_one_device" }, { token: "bbb222_member_two_device" }],
  });
  const res = await handler(hook());
  assert.equal(res.status, 200);
  assert.equal(Object.keys((await res.json()).results).length, 2);
  const lookups = calls.filter((c) => c.url.includes("device_tokens"));
  assert.equal(lookups.length, 1);
  assert.match(lookups[0].url, new RegExp(`user_id=in\\.\\(${RECIP},${R2}\\)`));
  assert.equal(calls.filter((c) => c.url.includes("fcm.googleapis.com")).length, 2);
});
