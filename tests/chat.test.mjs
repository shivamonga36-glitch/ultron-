import test from "node:test";
import assert from "node:assert/strict";
import handler from "../netlify/functions/chat.mjs";

process.env.GEMINI_API_KEY = "test-key";
process.env.ULTRON_ACCESS_TOKEN = "t".repeat(32);
const good = { messages: [{ role: "user", text: "hi" }] };
const call = (body, token = "t".repeat(32)) => handler(new Request("http://x/api/chat", {
  method: "POST", headers: { authorization: `Bearer ${token}` }, body: JSON.stringify(body),
}));

test("rejects a wrong token", async () => assert.equal((await call(good, "nope")).status, 401));
test("rejects bad input", async () => assert.equal((await call({ messages: [] })).status, 400));
test("streams the upstream reply", async () => {
  globalThis.fetch = async () => new Response("data: ok\n\n");
  const res = await call(good);
  assert.equal(res.status, 200);
  assert.equal(await res.text(), "data: ok\n\n");
});
test("reports rate limits", async () => {
  globalThis.fetch = async () => new Response("", { status: 429 });
  assert.equal((await call(good)).status, 429);
});
