// Daily announcement for Tabungan Pintar (Teori 11, "Cara 2": a data message sent by a server through
// FCM HTTP v1, authorised with an OAuth access token from a service account key).
//
// pg_cron calls this function once a day (supabase/migrations/*_pengumuman_harian.sql). The message always
// goes to the topic "pengumuman", which devices join when the player turns announcements on in Rekor; no
// device token is ever sent here or stored anywhere. The app's GameMessagingService reads the data keys
// "judul", "isi" and "tab" and shows the notification only while the player's switch is on.
//
// Secrets live only in this function's environment, set in the Supabase dashboard:
//   FCM_SERVICE_ACCOUNT  the whole JSON key from Firebase console → Project settings → Service accounts
//   PENGUMUMAN_SECRET    the same value as the Vault secret "pengumuman_secret" that pg_cron sends
// Deployed with JWT verification off, because the app's publishable key is public; the shared secret in
// the x-pengumuman-secret header is what keeps anyone else from sending announcements.
import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const TOPIC = "pengumuman";
const TABS = new Set(["main", "shop", "rekor", "judi"]);
const MAX_TITLE = 60;
const MAX_BODY = 200;
/** An announcement that could not be delivered within six hours is dropped rather than shown late. */
const TIME_TO_LIVE = "21600s";

type ServiceAccount = { project_id: string; client_email: string; private_key: string };

Deno.serve(async (req: Request) => {
  if (req.method !== "POST") return json({ error: "method_not_allowed" }, 405);

  const expected = Deno.env.get("PENGUMUMAN_SECRET") ?? "";
  const given = req.headers.get("x-pengumuman-secret") ?? "";
  if (expected.length === 0 || !(await sameSecret(given, expected))) {
    return json({ error: "unauthorized" }, 401);
  }

  let input: Record<string, unknown>;
  try {
    input = await req.json();
  } catch {
    return json({ error: "invalid_json" }, 400);
  }
  const judul = typeof input.judul === "string" ? input.judul.trim() : "";
  const isi = typeof input.isi === "string" ? input.isi.trim() : "";
  const tab = typeof input.tab === "string" ? input.tab : "main";
  if (!judul || judul.length > MAX_TITLE || !isi || isi.length > MAX_BODY || !TABS.has(tab)) {
    return json({ error: "invalid_message" }, 400);
  }

  let account: ServiceAccount;
  try {
    account = JSON.parse(Deno.env.get("FCM_SERVICE_ACCOUNT") ?? "");
  } catch {
    return json({ error: "service_account_missing" }, 500);
  }
  if (!account?.project_id || !account.client_email || !account.private_key) {
    return json({ error: "service_account_incomplete" }, 500);
  }

  try {
    const accessToken = await googleAccessToken(account);
    const response = await fetch(
      `https://fcm.googleapis.com/v1/projects/${account.project_id}/messages:send`,
      {
        method: "POST",
        headers: { Authorization: `Bearer ${accessToken}`, "Content-Type": "application/json" },
        body: JSON.stringify({
          message: {
            topic: TOPIC,
            // Data only, as in the course: the app builds the notification and the tab to open.
            data: { judul, isi, tab },
            // High priority so Doze does not hold back a message that always shows a notification.
            android: { priority: "HIGH", ttl: TIME_TO_LIVE },
          },
        }),
      },
    );
    const result = await response.json().catch(() => ({}));
    if (!response.ok) {
      const status = result?.error?.status ?? null;
      console.error("FCM send failed", response.status, status);
      return json({ error: "fcm_failed", status: response.status, detail: status }, 502);
    }
    console.log("Announcement sent to topic", TOPIC);
    return json({ sent: true, name: result.name ?? null });
  } catch (error) {
    console.error("Announcement failed", error instanceof Error ? error.message : "unknown error");
    return json({ error: "send_failed" }, 502);
  }
});

/**
 * Exchanges a JWT signed with the service account's private key for a short-lived access token
 * (OAuth 2.0 JWT bearer grant, scope firebase.messaging). Signed with Web Crypto, so no library is needed.
 */
async function googleAccessToken(account: ServiceAccount): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  const header = { alg: "RS256", typ: "JWT" };
  const claims = {
    iss: account.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600,
  };
  const unsigned = `${base64url(JSON.stringify(header))}.${base64url(JSON.stringify(claims))}`;
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToDer(account.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const signature = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(unsigned));
  const assertion = `${unsigned}.${base64url(new Uint8Array(signature))}`;

  const response = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion }),
  });
  const result = await response.json().catch(() => ({}));
  if (!response.ok || typeof result.access_token !== "string") {
    throw new Error(`token exchange failed: ${response.status} ${result.error ?? ""}`.trim());
  }
  return result.access_token;
}

/** The PKCS#8 bytes inside the service account's "-----BEGIN PRIVATE KEY-----" block. */
function pemToDer(pem: string): Uint8Array {
  const base64 = pem.replace(/-----(BEGIN|END) PRIVATE KEY-----/g, "").replace(/\s+/g, "");
  return Uint8Array.from(atob(base64), (char) => char.charCodeAt(0));
}

function base64url(input: string | Uint8Array): string {
  const bytes = typeof input === "string" ? new TextEncoder().encode(input) : input;
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

/** Compares the two secrets through their SHA-256 digests, in time that does not depend on where they differ. */
async function sameSecret(given: string, expected: string): Promise<boolean> {
  const encoder = new TextEncoder();
  const [a, b] = await Promise.all([
    crypto.subtle.digest("SHA-256", encoder.encode(given)),
    crypto.subtle.digest("SHA-256", encoder.encode(expected)),
  ]);
  const x = new Uint8Array(a);
  const y = new Uint8Array(b);
  let difference = 0;
  for (let i = 0; i < x.length; i++) difference |= x[i] ^ y[i];
  return difference === 0;
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}
