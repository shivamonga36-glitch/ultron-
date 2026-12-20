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
test("search without a key says so", async () =>
  assert.equal((await call({ ...good, search: true })).status, 501));
test("search sends sources first and passes memory", async () => {
  process.env.TAVILY_API_KEY = "k";
  let sent;
  globalThis.fetch = async (url, init) => {
    if (String(url).includes("tavily")) {
      return Response.json({ results: [{ title: "T", url: "https://e.com", content: "c" }] });
    }
    sent = JSON.parse(init.body);
    return new Response("data: ok\n\n");
  };
  const text = await (await call({ ...good, search: true, memories: ["likes tea"] })).text();
  assert.ok(text.startsWith('data: {"sources"') && text.endsWith("data: ok\n\n"));
  assert.match(sent.systemInstruction.parts[0].text, /likes tea/);
});
test("mode changes the speaking style only when asked", async () => {
  let system;
  globalThis.fetch = async (url, init) => {
    system = JSON.parse(init.body).systemInstruction.parts[0].text;
    return new Response("data: ok\n\n");
  };
  await call(good);
  assert.doesNotMatch(system, /boss/);
  await call({ ...good, mode: "shikari" });
  assert.match(system, /Shikari mode/);
});
