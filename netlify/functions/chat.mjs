// POST /api/chat  { messages: [{ role: "user" | "model", text }] }
// Streams Gemini's server-sent events back to the app.
import { createHash, timingSafeEqual } from "node:crypto";

const MAX_MESSAGES = 30;
const MAX_CHARS = 24000;
const SYSTEM = "You are ULTRON, a helpful personal AI assistant. Reply in the user's language " +
  "(Hindi, Hinglish or English). Explain simply. If you do not know something, say so. " +
  "You have no internet search or phone control yet; never pretend otherwise.";

const digest = (s) => createHash("sha256").update(s).digest();
const fail = (status, error) => Response.json({ error }, { status });

export default async (req) => {
  if (req.method !== "POST") return fail(405, "Use POST");

  const key = process.env.GEMINI_API_KEY;
  const token = process.env.ULTRON_ACCESS_TOKEN;
  if (!key || !token || token.length < 24) return fail(500, "Server is not configured");

  const auth = req.headers.get("authorization") ?? "";
  if (!timingSafeEqual(digest(auth), digest(`Bearer ${token}`))) return fail(401, "Unauthorized");

  let messages;
  try { ({ messages } = await req.json()); } catch { return fail(400, "Invalid JSON"); }
  const valid = Array.isArray(messages) && messages.length > 0 && messages.length <= MAX_MESSAGES &&
    messages.every((m) => (m?.role === "user" || m?.role === "model") &&
      typeof m.text === "string" && m.text.length > 0) &&
    messages.reduce((n, m) => n + m.text.length, 0) <= MAX_CHARS;
  if (!valid) return fail(400, "Invalid or too long conversation");

  const model = process.env.GEMINI_MODEL || "gemini-3.8-flash";
  let upstream;
  try {
    upstream = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:streamGenerateContent?alt=sse`,
      {
        method: "POST",
        headers: { "content-type": "application/json", "x-goog-api-key": key },
        body: JSON.stringify({
          systemInstruction: { parts: [{ text: SYSTEM }] },
          contents: messages.map((m) => ({ role: m.role, parts: [{ text: m.text }] })),
          generationConfig: { maxOutputTokens: 4096 },
        }),
        signal: AbortSignal.timeout(55000),
      },
    );
  } catch {
    return fail(504, "AI service did not respond");
  }
  if (upstream.status === 429) return fail(429, "Free limit reached. Try again later.");
  if (!upstream.ok) {
    console.error("Gemini error status", upstream.status);
    return fail(502, `AI service error (${upstream.status})`);
  }
  return new Response(upstream.body, {
    headers: { "content-type": "text/event-stream", "cache-control": "no-store" },
  });
};

export const config = { path: "/api/chat" };
