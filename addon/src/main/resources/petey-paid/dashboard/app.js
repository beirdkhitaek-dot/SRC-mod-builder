// TunnelFly dashboard. Made by Petey. Talks only to the game on this PC, through the address this page was opened with.
"use strict";

const $ = (id) => document.getElementById(id);
let settingsRev = null;
let pendingSettings = null;
let lastOk = 0;

async function api(path, body) {
  const options = body === undefined
    ? { cache: "no-store" }
    : { method: "POST", cache: "no-store", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body) };
  const res = await fetch(path, options);
  let json = {};
  try { json = await res.json(); } catch (e) { /* not JSON */ }
  if (!res.ok && json.ok === undefined) json = { ok: false, message: "The game answered " + res.status + "." };
  return json;
}

function num(n) { return Number(n).toLocaleString("en-US"); }

function duration(seconds) {
  const s = Math.max(0, Math.floor(seconds));
  const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), r = s % 60;
  if (h > 0) return h + " h " + String(m).padStart(2, "0") + " m";
  if (m > 0) return m + " m " + String(r).padStart(2, "0") + " s";
  return r + " s";
}

function money(n) {
  if (n >= 1e9) return "$ " + (n / 1e9).toFixed(2) + "B";
  if (n >= 1e6) return "$ " + (n / 1e6).toFixed(2) + "M";
  if (n >= 1e3) return "$ " + (n / 1e3).toFixed(1) + "K";
  return "$ " + Math.round(n);
}

const ROWS = [
  ["Time flying", (s) => duration(s.flySeconds)],
  ["Time digging", (s) => duration(s.digSeconds)],
  ["Blocks flown", (s) => num(s.blocksFlown)],
  ["Tunnels found", (s) => num(s.tunnels)],
  ["Bases found", (s) => num(s.bases)],
  ["Deaths", (s) => num(s.deaths)],
  ["Totems popped", (s) => num(s.totemsPopped)],
  ["Rockets used", (s) => num(s.rockets)],
  ["Money spent on supplies", (s) => money(s.moneySpent)],
];

function showStatus(st) {
  $("version").textContent = st.version || "";
  $("doing").textContent = st.inWorld ? st.doing : (st.on ? st.doing + " (not in a world)" : "Not in a world");
  $("pos").textContent = st.inWorld ? st.x + " " + st.y + " " + st.z : "-";
  $("speed").textContent = st.inWorld ? st.speed.toFixed(1) + " b/s" : "-";
  $("prop").textContent = st.propulsion || "-";
  $("health").textContent = st.inWorld ? st.health + " / " + st.maxHealth : "-";
  $("food").textContent = st.inWorld ? st.food + " / 20" : "-";
  $("totems").textContent = st.inWorld ? num(st.totems) : "-";
  $("rockets").textContent = st.inWorld ? num(st.rockets) : "-";
  const last = st.last || {};
  $("last").textContent = last.tag ? "Last: " + last.tag + (last.info ? ": " + last.info : "") + " (" + last.secondsAgo + " s ago)" : "";
  $("start").disabled = st.on || !st.inWorld;
  $("stop").disabled = !st.on;
  $("rtp").disabled = !st.on;
  $("runHead").textContent = st.runActive ? "This run" : "Last run";
  const body = $("stats");
  body.textContent = "";
  for (const [label, show] of ROWS) {
    const tr = document.createElement("tr");
    const a = document.createElement("td");
    a.textContent = label;
    const b = document.createElement("td");
    b.className = "num";
    b.textContent = show(st.run);
    const c = document.createElement("td");
    c.className = "num";
    c.textContent = show(st.allTime);
    tr.append(a, b, c);
    body.append(tr);
  }
  if (settingsRev !== null && st.settingsRev !== settingsRev) loadSettings();
}

async function poll() {
  try {
    const st = await api("api/state");
    if (st.ts) {
      lastOk = Date.now();
      showStatus(st);
    }
  } catch (e) {
    if (Date.now() - lastOk > 3000) $("doing").textContent = "No answer from the game (closed?)";
  }
  setTimeout(poll, 500);
}

function say(text, bad) {
  const m = $("message");
  m.textContent = text;
  m.className = bad ? "bad" : "";
}

async function control(action) {
  if (action === "rtp" && !confirm("Send /rtp now?")) return;
  try {
    const r = await api("api/control", { action });
    say(r.message || (r.ok ? "Done." : "That didn't work."), !r.ok);
  } catch (e) {
    say("No answer from the game.", true);
  }
}

async function change(id, value) {
  try {
    const r = await api("api/setting", { id, value });
    if (r.ok && r.setting) {
      say(r.setting.name + " set.", false);
      replaceRow(r.setting);
    } else {
      say(r.message || "That didn't work.", true);
      loadSettings();
    }
  } catch (e) {
    say("No answer from the game.", true);
  }
}

function settingRow(s) {
  const row = document.createElement("div");
  row.className = "setting" + (s.kind === "list" || s.kind === "blocks" ? " list" : "") + (s.visible ? "" : " hidden");
  row.dataset.id = s.id;
  const name = document.createElement("div");
  name.className = "name";
  name.textContent = s.name;
  row.append(name);
  if (s.kind === "bool") {
    const box = document.createElement("input");
    box.type = "checkbox";
    box.checked = s.value;
    box.onchange = () => change(s.id, box.checked);
    row.append(box);
  } else if (s.kind === "number") {
    const input = document.createElement("input");
    input.type = "number";
    input.min = s.min;
    input.max = s.max;
    input.step = s.step > 0 ? s.step : "any";
    input.value = s.value;
    input.onchange = () => change(s.id, Number(input.value));
    const range = document.createElement("span");
    range.className = "small";
    range.textContent = s.min + " to " + s.max;
    row.append(input, range);
  } else if (s.kind === "mode") {
    const select = document.createElement("select");
    for (const m of s.modes) {
      const o = document.createElement("option");
      o.value = m;
      o.textContent = m;
      select.append(o);
    }
    select.value = s.value;
    select.onchange = () => change(s.id, select.value);
    row.append(select);
  } else if (s.kind === "list" || s.kind === "blocks") {
    const text = document.createElement("textarea");
    text.rows = Math.min(12, Math.max(3, s.value.length + 1));
    text.value = s.value.join("\n");
    const save = document.createElement("button");
    save.textContent = "Save";
    save.onclick = () => change(s.id, text.value.split("\n").map((t) => t.trim()).filter((t) => t));
    const hint = document.createElement("div");
    hint.className = "small";
    hint.textContent = s.kind === "blocks" ? (s.amounts ? "One block a line with its amount, like minecraft:chest=20" : "One block id a line, like minecraft:spawner") : "One item id (or #tag) a line";
    row.append(text, hint, save);
  } else {
    const v = document.createElement("span");
    v.className = "small";
    v.textContent = "change it in the game";
    row.append(v);
  }
  return row;
}

function replaceRow(s) {
  const old = document.querySelector('.setting[data-id="' + CSS.escape(s.id) + '"]');
  if (old) old.replaceWith(settingRow(s));
}

async function loadSettings() {
  const box = $("settings");
  // not while something in the list is being typed into: next time
  if (box.contains(document.activeElement) && document.activeElement.tagName !== "BUTTON") {
    clearTimeout(pendingSettings);
    pendingSettings = setTimeout(loadSettings, 1000);
    return;
  }
  try {
    const r = await api("api/settings");
    if (!r.settings) return;
    settingsRev = r.rev;
    box.textContent = "";
    box.className = "";
    for (const s of r.settings) box.append(settingRow(s));
  } catch (e) {
    box.textContent = "No answer from the game.";
  }
}

$("start").onclick = () => control("start");
$("stop").onclick = () => control("stop");
$("rtp").onclick = () => control("rtp");
poll();
loadSettings();
