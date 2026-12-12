"use strict";
const $ = (id) => document.getElementById(id);
const load = (k, d) => { try { return JSON.parse(localStorage.getItem("ultron." + k)) ?? d; } catch { return d; } };
const save = (k, v) => { try { localStorage.setItem("ultron." + k, JSON.stringify(v)); } catch {} };
const el = (tag, text, cls) => { const e = document.createElement(tag); if (text) e.textContent = text; if (cls) e.className = cls; return e; };

const prefs = { token: "", model: "gemini-3.8-flash", lang: "hi-IN", rate: 1, speak: false, ...load("prefs", {}) };
let memories = load("memories", []);
let chats = load("chats", []);
let current = null, busy = null, recog = null, screen = "home";

function go(name) {
  if (name === screen && $(name).classList.contains("on")) return;
  screen = name;
  document.querySelectorAll("section").forEach((s) => s.classList.toggle("on", s.id === name));
  if (name !== "voice") { $("wake").checked = false; stopListening(); }
  if (name === "history") renderHistory();
  if (name === "perms") permissions();
  if (name === "phone") deviceInfo();
  if (location.hash.slice(1) !== name) location.hash = name;
}
addEventListener("hashchange", () => go($(location.hash.slice(1)) ? location.hash.slice(1) : "home"));
document.querySelectorAll("[data-go]").forEach((b) => b.addEventListener("click", () => go(b.dataset.go)));

/* ---------- chat ---------- */
function bubble(m) {
  const d = el("div", m.text, "msg" + (m.role === "user" ? " user" : "") + (m.error ? " err" : ""));
  for (const s of m.sources ?? []) {
    if (!/^https?:\/\//i.test(s.url)) continue;
    const a = el("a", s.title || s.url); a.href = s.url; a.target = "_blank"; a.rel = "noopener"; d.append(a);
  }
  if (m.link) { const a = el("a", "Tap to open"); a.href = m.link; a.target = "_blank"; a.rel = "noopener"; d.append(a); }
  return d;
}
function render() {
  $("log").replaceChildren(...(current?.messages ?? []).map(bubble));
  $("log").scrollTop = $("log").scrollHeight;
}
function persist() { chats = chats.slice(0, 30); save("chats", chats); }

/* Commands handled on the device, without the AI. */
function localCommand(text) {
  const t = text.toLowerCase().trim().replace(/[.!?]+$/, "");
  const apps = { youtube: "https://www.youtube.com", whatsapp: "https://wa.me/", google: "https://www.google.com", chrome: "https://www.google.com", dialer: "tel:" };
  let m = t.match(/^(?:open )?(youtube|whatsapp|google|chrome|dialer)(?: kholo| khol do| open karo)?$/);
  if (m && t !== m[1]) return { text: `${m[1]} link is ready.`, link: apps[m[1]] };
  m = t.match(/^(?:remember that|yaad rakho(?: ki)?) (.+)$/);
  if (m) { addMemory(m[1]); return { text: "Saved to memory." }; }
  m = t.match(/^remind me in (\d+) (second|minute|hour)s? (?:to )?(.+)$/);
  if (m) {
    const ms = m[1] * { second: 1e3, minute: 6e4, hour: 36e5 }[m[2]];
    save("reminders", [...load("reminders", []), { at: Date.now() + ms, what: m[3] }]);
    return { text: `Reminder set. It only rings while ULTRON is open.` };
  }
  return null;
}

async function ask(text) {
  text = text.trim();
  if (!text || busy) return;
  if (!prefs.token) { go("settings"); alert("Enter your access password first."); return; }
  if (!current) { current = { title: text.slice(0, 40), messages: [] }; chats.unshift(current); }
  const chat = current;
  chat.messages.push({ role: "user", text });
  const local = localCommand(text);
  if (local) { chat.messages.push({ role: "model", ...local }); persist(); render(); say(local.text); return; }

  const reply = { role: "model", text: "" };
  let history = chat.messages.filter((m) => !m.error).slice(-30).map(({ role, text }) => ({ role, text }));
  while (history.length > 1 && history.reduce((n, m) => n + m.text.length, 0) > 24000) history.shift();
  busy = new AbortController();
  setBusy(true);
  chat.messages.push(reply); render();
  const node = $("log").lastChild;
  try {
    const res = await fetch("/api/chat", {
      method: "POST", signal: busy.signal,
      headers: { "content-type": "application/json", authorization: "Bearer " + prefs.token },
      body: JSON.stringify({ messages: history, memories, search: $("search").checked, model: prefs.model }),
    });
    if (!res.ok) throw new Error(((await res.json().catch(() => ({}))).error || "Server error") + ` (${res.status})`);
    const reader = res.body.pipeThrough(new TextDecoderStream()).getReader();
    let buffer = "";
    for (;;) {
      const { value, done } = await reader.read();
      buffer += value ?? "";
      const lines = buffer.split("\n");
      buffer = done ? "" : lines.pop();
      for (const line of lines) {
        if (!line.startsWith("data:")) continue;
        const data = JSON.parse(line.slice(5));
        if (data.sources) reply.sources = data.sources;
        for (const p of data.candidates?.[0]?.content?.parts ?? []) if (p.text && !p.thought) reply.text += p.text;
      }
      if (current === chat && node.isConnected) { node.textContent = reply.text; $("log").scrollTop = $("log").scrollHeight; }
      if (done) break;
    }
    if (!reply.text) throw new Error("The AI returned no text");
    say(reply.text);
  } catch (e) {
    if (e.name !== "AbortError") {
      reply.error = true;
      reply.text = navigator.onLine ? e.message : "No internet connection.";
      $("vtext").textContent = reply.text;
    } else if (!reply.text) reply.text = "Stopped.";
  }
  busy = null; setBusy(false); persist();
  if (current === chat) render();
}
function setBusy(on) {
  $("send").textContent = on ? "Stop" : "Send";
  $("status").textContent = on ? "Thinking..." : "";
  $("vcore").classList.toggle("busy", on);
}

/* ---------- voice ---------- */
function say(text) {
  if (screen === "voice") $("vtext").textContent = text;
  if (!window.speechSynthesis || (screen !== "voice" && !prefs.speak)) return;
  speechSynthesis.cancel();
  const u = new SpeechSynthesisUtterance(text.replace(/[*#`_]|\[\d+\]/g, ""));
  u.lang = /[ऀ-ॿ]/.test(text) ? "hi-IN" : "en-IN";
  u.rate = +prefs.rate;
  u.onstart = () => $("wave").classList.add("on");
  u.onend = u.onerror = () => { $("wave").classList.remove("on"); if ($("wake").checked) listen(true); };
  speechSynthesis.speak(u);
}
function stopListening() {
  if (recog) { recog.onend = null; recog.abort(); recog = null; }
  $("wave").classList.remove("on");
  $("status").textContent = "";
}
function listen(forWake) {
  const Speech = window.SpeechRecognition || window.webkitSpeechRecognition;
  if (!Speech) { $("vtext").textContent = "Voice input is not supported here. Use Chrome."; return; }
  stopListening();
  speechSynthesis?.cancel();
  const r = new Speech();
  recog = r;
  r.lang = prefs.lang;
  let failed = false;
  r.onresult = (e) => {
    let said = e.results[e.results.length - 1][0].transcript.trim();
    if (forWake) {
      const m = said.match(/(?:hey|hi|हे)\s*(?:ultron|ultra\s*on|अल्ट्रॉन)[\s,]*(.*)/i);
      if (!m) return;
      said = m[1];
      if (!said) { stopListening(); listen(false); return; }
    }
    $("vtext").textContent = said;
    stopListening();
    ask(said);
  };
  r.onerror = (e) => {
    if (e.error === "no-speech" || e.error === "aborted") return;
    failed = true; $("wake").checked = false;
    $("vtext").textContent = "Microphone error: " + e.error;
  };
  r.onend = () => {
    recog = null; $("wave").classList.remove("on"); $("status").textContent = "";
    if (!failed && $("wake").checked && !busy && !speechSynthesis?.speaking) setTimeout(() => $("wake").checked && !recog && listen(true), 500);
  };
  r.start();
  $("status").textContent = forWake ? "● Waiting for Hey ULTRON" : "● Listening";
  if (!forWake) { $("wave").classList.add("on"); $("vtext").textContent = "Listening..."; }
}

/* ---------- memory, history, device ---------- */
function addMemory(text) { memories = [...memories, text.slice(0, 200)].slice(-20); save("memories", memories); renderMemory(); }
function renderMemory() {
  $("memlist").replaceChildren(...memories.map((m, i) => {
    const li = el("li"), edit = el("button", "Edit"), del = el("button", "Delete");
    edit.onclick = () => { const v = prompt("Edit memory", m)?.trim(); if (v) { memories[i] = v.slice(0, 200); save("memories", memories); renderMemory(); } };
    del.onclick = () => { memories.splice(i, 1); save("memories", memories); renderMemory(); };
    li.append(el("span", m), edit, del);
    return li;
  }));
}
function renderHistory() {
  $("histlist").replaceChildren(...chats.map((c, i) => {
    const li = el("li"), open = el("button", c.title), del = el("button", "Delete");
    open.onclick = () => { current = c; render(); go("chat"); };
    del.onclick = () => { if (current === c) { current = null; render(); } chats.splice(i, 1); persist(); renderHistory(); };
    li.append(open, del);
    return li;
  }));
}
async function deviceInfo() {
  let text = `Screen ${window.screen.width}×${window.screen.height}. ${navigator.onLine ? "Online" : "Offline"}.`;
  try { const b = await navigator.getBattery(); text += ` Battery ${Math.round(b.level * 100)}%${b.charging ? ", charging" : ""}.`; } catch {}
  $("device").textContent = text;
}
async function permissions() {
  try { $("pmic").textContent = (await navigator.permissions.query({ name: "microphone" })).state; } catch {}
  $("pnote").textContent = window.Notification?.permission ?? "not supported";
}
setInterval(() => {
  const all = load("reminders", []), due = all.filter((r) => r.at <= Date.now());
  if (!due.length) return;
  save("reminders", all.filter((r) => r.at > Date.now()));
  for (const r of due) alert("Reminder: " + r.what);
}, 5000);

/* ---------- wiring ---------- */
$("form").onsubmit = (e) => {
  e.preventDefault();
  if (busy) return busy.abort();
  const text = $("text").value; $("text").value = ""; ask(text);
};
$("newchat").onclick = () => { busy?.abort(); current = null; render(); };
$("mic").onclick = () => { go("voice"); listen(false); };
$("talk").onclick = () => listen(false);
$("stop").onclick = () => { $("wake").checked = false; stopListening(); speechSynthesis?.cancel(); busy?.abort(); $("vtext").textContent = "Stopped"; };
$("wake").onchange = () => ($("wake").checked ? listen(true) : stopListening());
document.addEventListener("visibilitychange", () => { if (document.hidden) { $("wake").checked = false; stopListening(); } });
$("memform").onsubmit = (e) => { e.preventDefault(); const v = $("memtext").value.trim(); if (v) addMemory(v); $("memtext").value = ""; };
$("clearhist").onclick = () => { if (confirm("Delete all chat history?")) { busy?.abort(); chats = []; current = null; persist(); render(); renderHistory(); } };
$("askmic").onclick = async () => { try { (await navigator.mediaDevices.getUserMedia({ audio: true })).getTracks().forEach((t) => t.stop()); } catch {} permissions(); };
$("asknote").onclick = async () => { await window.Notification?.requestPermission(); permissions(); };
for (const k of ["token", "model", "lang", "rate"]) $(k).value = prefs[k];
$("speak").checked = prefs.speak;
$("save").onclick = () => {
  Object.assign(prefs, { token: $("token").value.trim(), model: $("model").value, lang: $("lang").value, rate: +$("rate").value, speak: $("speak").checked });
  save("prefs", prefs); go("chat");
};
renderMemory(); render();
go($(location.hash.slice(1))?.tagName === "SECTION" ? location.hash.slice(1) : "home");
