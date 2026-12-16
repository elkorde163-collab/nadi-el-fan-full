import "dotenv/config";
import express, { Request, Response, NextFunction } from "express";
import cors from "cors";
import helmet from "helmet";
import { RtcTokenBuilder, RtcRole } from "agora-token";

const app = express();
app.use(helmet());
app.use(cors());
app.use(express.json({ limit: "32kb" }));

const projectId = process.env.FIREBASE_PROJECT_ID || "";
const webApiKey = process.env.FIREBASE_WEB_API_KEY || "";
const firestoreBase = `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/databases/(default)/documents`;

interface AuthedRequest extends Request { uid?: string; idToken?: string; }

function firestoreValue(value: any): any {
  if (!value || typeof value !== "object") return value;
  if ("stringValue" in value) return value.stringValue;
  if ("integerValue" in value) return Number(value.integerValue);
  if ("doubleValue" in value) return Number(value.doubleValue);
  if ("booleanValue" in value) return value.booleanValue;
  if ("nullValue" in value) return null;
  if ("timestampValue" in value) return value.timestampValue;
  if ("arrayValue" in value) return (value.arrayValue.values || []).map(firestoreValue);
  if ("mapValue" in value) return firestoreFields(value.mapValue.fields || {});
  return undefined;
}
function firestoreFields(fields: Record<string, any>): Record<string, any> {
  return Object.fromEntries(Object.entries(fields).map(([key, value]) => [key, firestoreValue(value)]));
}
function documentData(doc: any): Record<string, any> {
  return firestoreFields(doc?.fields || {});
}

async function firebaseFetch(path: string, idToken: string, init: RequestInit = {}): Promise<any> {
  const response = await fetch(`${firestoreBase}/${path}`, {
    ...init,
    headers: {
      Authorization: `Bearer ${idToken}`,
      "Content-Type": "application/json",
      ...(init.headers || {}),
    },
  });
  const body = await response.json().catch(() => ({}));
  if (!response.ok) {
    const error = new Error(body?.error?.message || `Firestore request failed (${response.status})`);
    (error as any).status = response.status;
    throw error;
  }
  return body;
}

async function requireFirebaseAuth(req: AuthedRequest, res: Response, next: NextFunction): Promise<void> {
  const header = req.headers.authorization || "";
  const idToken = header.startsWith("Bearer ") ? header.slice(7).trim() : "";
  if (!idToken) {
    res.status(401).json({ error: "Missing Authorization Bearer token" });
    return;
  }
  if (!projectId || !webApiKey) {
    res.status(503).json({ error: "Firebase REST authentication is not configured" });
    return;
  }
  try {
    // Identity Toolkit validates the Firebase ID token and returns its verified UID.
    const response = await fetch(`https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${encodeURIComponent(webApiKey)}`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ idToken }),
    });
    const payload = await response.json().catch(() => ({}));
    const user = payload?.users?.[0];
    if (!response.ok || !user?.localId || user.disabled === true) {
      res.status(401).json({ error: "Invalid Firebase ID token" });
      return;
    }
    req.uid = String(user.localId);
    req.idToken = idToken;
    next();
  } catch (error) {
    console.error("Firebase token verification failed", error);
    res.status(503).json({ error: "Firebase authentication service unavailable" });
  }
}

app.get("/health", (_req, res) => {
  res.json({ status: "ok", service: "nadi-el-fan-backend", auth: "firebase-rest" });
});

app.get("/api/agora/token", requireFirebaseAuth, async (req: AuthedRequest, res) => {
  try {
    const uid = req.uid!;
    const idToken = req.idToken!;
    const channel = String(req.query.channel || "").trim();
    const uidNum = Number(req.query.uid ?? 0);

    if (!/^[A-Za-z0-9_-]{1,64}$/.test(channel)) {
      res.status(400).json({ error: "Invalid channel name" });
      return;
    }
    if (!Number.isInteger(uidNum) || uidNum < 0 || uidNum > 0xffffffff) {
      res.status(400).json({ error: "Invalid Agora UID" });
      return;
    }

    const appId = process.env.AGORA_APP_ID || "";
    const appCertificate = process.env.AGORA_APP_CERTIFICATE || "";
    if (!/^[A-Fa-f0-9]{32}$/.test(appId) || !appCertificate || appCertificate.startsWith("YOUR_")) {
      res.status(503).json({ error: "Agora credentials are not configured on the server" });
      return;
    }

    const [roomDoc, participantDoc] = await Promise.all([
      firebaseFetch(`rooms/${encodeURIComponent(channel)}`, idToken),
      firebaseFetch(`rooms/${encodeURIComponent(channel)}/participants/${encodeURIComponent(uid)}`, idToken),
    ]);
    const room = documentData(roomDoc);
    const participant = documentData(participantDoc);

    if (!roomDoc.name) {
      res.status(404).json({ error: "Voice room not found" });
      return;
    }
    if (!participantDoc.name) {
      res.status(403).json({ error: "Join the room before requesting an audio token" });
      return;
    }
    if (room.active === false) {
      res.status(403).json({ error: "This voice room is closed" });
      return;
    }
    const bannedUids: string[] = Array.isArray(room.bannedUids) ? room.bannedUids : [];
    if (bannedUids.includes(uid)) {
      res.status(403).json({ error: "You are banned from this voice room" });
      return;
    }

    // Speaker authorization comes only from the participant document protected by Firestore rules.
    const participantRole = String(participant.role || "").toUpperCase();
    const canPublish = room.ownerId === uid ||
      participantRole === "HOST" ||
      (Number.isInteger(participant.seatIndex) && participant.seatIndex >= 0);
    const role = canPublish ? RtcRole.PUBLISHER : RtcRole.SUBSCRIBER;
    const expireSeconds = 3600;
    const privilegeExpiredTs = Math.floor(Date.now() / 1000) + expireSeconds;
    const token = RtcTokenBuilder.buildTokenWithUid(
      appId, appCertificate, channel, uidNum, role, expireSeconds, privilegeExpiredTs
    );
    res.set("Cache-Control", "no-store");
    res.json({ token, channel, uid: uidNum, expiresIn: expireSeconds });
  } catch (error: any) {
    const status = Number(error?.status);
    if (status === 403 || status === 404) {
      res.status(403).json({ error: "You are not authorized to access this room" });
      return;
    }
    console.error("Agora token generation failed", error);
    res.status(502).json({ error: "Unable to verify room membership with Firestore" });
  }
});

const searchRateLimitMap = new Map<string, { count: number; resetAt: number }>();
function stringFilter(field: string, value: string) {
  return { fieldFilter: { field: { fieldPath: field }, op: "EQUAL", value: { stringValue: value } } };
}

app.get("/api/users/search", requireFirebaseAuth, async (req: AuthedRequest, res) => {
  const uid = req.uid!;
  const now = Date.now();
  const bucket = searchRateLimitMap.get(uid);
  if (bucket && bucket.resetAt > now) {
    if (bucket.count >= 25) {
      res.status(429).json({ error: "Too many search requests. Please wait a minute." });
      return;
    }
    bucket.count += 1;
  } else {
    searchRateLimitMap.set(uid, { count: 1, resetAt: now + 60_000 });
  }

  const rawQuery = String(req.query.q || "").trim();
  if (rawQuery.length < 2 || rawQuery.length > 40) {
    res.status(400).json({ error: "Provide an exact Public ID or exact username." });
    return;
  }

  try {
    const queries = [rawQuery.toUpperCase(), rawQuery.toLowerCase()];
    const responses = await Promise.all(queries.map((value, index) => {
      const field = index === 0 ? "publicId" : "usernameLower";
      const structuredQuery = {
        from: [{ collectionId: "profiles" }],
        where: { compositeFilter: { op: "AND", filters: [
          stringFilter("visibility", "PUBLIC"),
          stringFilter(field, value),
        ] } },
        limit: 5,
      };
      return fetch(`${firestoreBase}:runQuery`, {
        method: "POST",
        headers: { Authorization: `Bearer ${req.idToken}`, "Content-Type": "application/json" },
        body: JSON.stringify({ structuredQuery }),
      }).then(async response => {
        const body = await response.json().catch(() => []);
        if (!response.ok) throw new Error(body?.error?.message || "Profile search failed");
        return body;
      });
    }));

    const seen = new Set<string>();
    const results: Array<Record<string, unknown>> = [];
    for (const rows of responses) {
      for (const row of rows) {
        const doc = row.document;
        if (!doc?.name) continue;
        const d = documentData(doc);
        const userId = String(d.userId || doc.name.split("/").pop());
        if (userId === uid || seen.has(userId)) continue;
        seen.add(userId);
        results.push({
          userId,
          publicId: d.publicId || "",
          username: d.username || "",
          avatarUrl: d.avatarUrl || "",
          level: Number(d.level || 1),
          membershipTier: d.membershipTier || "STANDARD",
          online: Boolean(d.online),
        });
      }
    }
    res.json({ results });
  } catch (error) {
    console.error("Profile search failed", error);
    res.status(502).json({ error: "Unable to search profiles with Firestore" });
  }
});

// Wallet transfers are intentionally paused until a rules-enforced, atomic transfer
// flow is implemented. Never fall back to an Admin SDK or client-trusted balance.
app.post("/api/gifts/send", requireFirebaseAuth, (_req, res) => {
  res.status(503).json({
    error: "Gift transfers are temporarily unavailable while secure Firestore transactions are being migrated.",
  });
});

const port = Number(process.env.PORT || 8080);
app.listen(port, () => console.log(`NADI EL FAN backend listening on port ${port}`));
