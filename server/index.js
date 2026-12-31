import express from "express";
import cors from "cors";
import dotenv from "dotenv";
import fs from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

dotenv.config();
const app = express();
const PORT = Number(process.env.PORT || 3001);
const __dirname = path.dirname(fileURLToPath(import.meta.url));
const dataDir = path.join(__dirname, "data");
const picksFile = path.join(dataDir, "picks.json");

app.use(cors({ origin: process.env.CLIENT_ORIGIN?.split(",") || true }));
app.use(express.json({ limit: "1mb" }));

async function readPicks() {
  await fs.mkdir(dataDir, { recursive: true });
  try { return JSON.parse(await fs.readFile(picksFile, "utf8")); }
  catch { await fs.writeFile(picksFile, "[]"); return []; }
}
async function writePicks(picks) {
  await fs.mkdir(dataDir, { recursive: true });
  await fs.writeFile(picksFile, JSON.stringify(picks, null, 2));
}
const configured = () => Boolean(process.env.API_SPORTS_KEY);
const apiHeaders = { "x-apisports-key": process.env.API_SPORTS_KEY || "" };

app.get("/api/health", (_req, res) => res.json({
  ok: true,
  app: "NEXUS PREDICT AI",
  sportsProviderConfigured: configured(),
  aiConfigured: Boolean(process.env.AI_API_KEY && process.env.AI_BASE_URL),
  timestamp: new Date().toISOString()
}));

// API-Sports football fixtures. A valid API-Sports key and plan are required.
app.get("/api/fixtures/football", async (req, res) => {
  if (!configured()) return res.status(503).json({ error: "Sports provider is not configured. Add API_SPORTS_KEY to .env." });
  try {
    const date = req.query.date || new Date().toISOString().slice(0, 10);
    const league = req.query.league ? `&league=${encodeURIComponent(req.query.league)}` : "";
    const url = `https://v3.football.api-sports.io/fixtures?date=${encodeURIComponent(date)}${league}`;
    const response = await fetch(url, { headers: apiHeaders });
    const body = await response.json();
    if (!response.ok) return res.status(response.status).json({ error: "Football provider request failed", details: body });
    res.json({ source: "API-Sports", response: body.response || [], errors: body.errors || {} });
  } catch (error) { res.status(502).json({ error: "Unable to reach football provider", details: error.message }); }
});

// API-Sports basketball endpoint. League/season coverage depends on provider subscription.
app.get("/api/fixtures/basketball", async (req, res) => {
  if (!configured()) return res.status(503).json({ error: "Sports provider is not configured. Add API_SPORTS_KEY to .env." });
  try {
    const date = req.query.date || new Date().toISOString().slice(0, 10);
    const url = `https://v1.basketball.api-sports.io/games?date=${encodeURIComponent(date)}`;
    const response = await fetch(url, { headers: apiHeaders });
    const body = await response.json();
    if (!response.ok) return res.status(response.status).json({ error: "Basketball provider request failed", details: body });
    res.json({ source: "API-Sports", response: body.response || [], errors: body.errors || {} });
  } catch (error) { res.status(502).json({ error: "Unable to reach basketball provider", details: error.message }); }
});

app.get("/api/picks", async (_req, res) => res.json(await readPicks()));
app.post("/api/picks", async (req, res) => {
  const { event, market, selection, notes = "" } = req.body || {};
  if (!event || !market || !selection) return res.status(400).json({ error: "event, market and selection are required" });
  const picks = await readPicks();
  const pick = { id: crypto.randomUUID(), event, market, selection, notes, status: "pending", createdAt: new Date().toISOString() };
  picks.unshift(pick);
  await writePicks(picks);
  res.status(201).json(pick);
});
app.patch("/api/picks/:id", async (req, res) => {
  const allowed = ["won", "lost", "void", "pending"];
  if (!allowed.includes(req.body?.status)) return res.status(400).json({ error: "Invalid status" });
  const picks = await readPicks();
  const index = picks.findIndex(p => p.id === req.params.id);
  if (index < 0) return res.status(404).json({ error: "Pick not found" });
  picks[index].status = req.body.status;
  picks[index].settledAt = new Date().toISOString();
  await writePicks(picks);
  res.json(picks[index]);
});

// OpenAI-compatible AI endpoint. The API key remains on the server.
app.post("/api/ai/analyze", async (req, res) => {
  const { event, stats = {}, market = "match outcome" } = req.body || {};
  if (!event) return res.status(400).json({ error: "event is required" });
  if (!process.env.AI_API_KEY || !process.env.AI_BASE_URL) {
    return res.status(503).json({ error: "AI is not configured. Add AI_BASE_URL and AI_API_KEY to server .env." });
  }
  try {
    const base = process.env.AI_BASE_URL.replace(/\/+$/, "");
    const response = await fetch(`${base}/chat/completions`, {
      method: "POST",
      headers: { "Authorization": `Bearer ${process.env.AI_API_KEY}`, "Content-Type": "application/json" },
      body: JSON.stringify({
        model: process.env.AI_MODEL || "gpt-4o-mini",
        temperature: 0.2,
        messages: [
          { role: "system", content: "You are a cautious sports analysis assistant. Analyze only the supplied information. Never invent injuries, odds, form, or statistics. State missing data clearly. Give a concise evidence-based assessment, key uncertainties, and a confidence range. Do not promise outcomes or encourage chasing losses." },
          { role: "user", content: JSON.stringify({ event, requestedMarket: market, suppliedStats: stats }) }
        ]
      })
    });
    const body = await response.json();
    if (!response.ok) return res.status(response.status).json({ error: "AI provider request failed", details: body });
    res.json({ analysis: body.choices?.[0]?.message?.content || "No analysis returned", model: body.model || process.env.AI_MODEL || "configured model" });
  } catch (error) { res.status(502).json({ error: "Unable to reach AI provider", details: error.message }); }
});

// Lightweight admin endpoint protected by a server-side token.
app.get("/api/admin/summary", async (req, res) => {
  if (!process.env.ADMIN_TOKEN || req.headers.authorization !== `Bearer ${process.env.ADMIN_TOKEN}`)
    return res.status(401).json({ error: "Unauthorized" });
  const picks = await readPicks();
  const settled = picks.filter(p => ["won", "lost", "void"].includes(p.status));
  const wins = settled.filter(p => p.status === "won").length;
  res.json({
    totalPicks: picks.length,
    pending: picks.filter(p => p.status === "pending").length,
    won: wins,
    lost: settled.filter(p => p.status === "lost").length,
    void: settled.filter(p => p.status === "void").length,
    settledAccuracy: settled.length ? Math.round((wins / settled.filter(p => p.status !== "void").length) * 100) : null
  });
});

app.listen(PORT, () => console.log(`NEXUS API listening on port ${PORT}`));
