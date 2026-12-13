import { createHandler } from "./handler.ts";

// SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY are injected by Supabase automatically.
// WEBHOOK_SECRET and FIREBASE_SERVICE_ACCOUNT are set with `supabase secrets set`.
const handler = createHandler({
  env: {
    SUPABASE_URL: Deno.env.get("SUPABASE_URL")!,
    SUPABASE_SERVICE_ROLE_KEY: Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
    WEBHOOK_SECRET: Deno.env.get("WEBHOOK_SECRET")!,
    FIREBASE_SERVICE_ACCOUNT: Deno.env.get("FIREBASE_SERVICE_ACCOUNT")!,
  },
  fetch,
  nowSeconds: () => Math.floor(Date.now() / 1000),
});

Deno.serve(async (req) => {
  try {
    return await handler(req);
  } catch (e) {
    console.error("notify failed", e instanceof Error ? e.message : "unknown"); // never log payloads
    return new Response(JSON.stringify({ error: "internal" }), { status: 500 });
  }
});
