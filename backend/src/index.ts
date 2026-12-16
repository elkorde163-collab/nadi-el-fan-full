import "dotenv/config";
import express, { Request, Response, NextFunction } from "express";
import cors from "cors";
import helmet from "helmet";
import { RtcTokenBuilder, RtcRole } from "agora-token";

const app = express();
app.disable("x-powered-by");
app.use(helmet());
app.use(express.json({ limit: "32kb" }));

// Native Android clients do not need CORS. Add only trusted web origins if a web
// client is introduced; never reflect arbitrary Origin headers.
const allowedOrigins = (process.env.CORS_ORIGINS || "")
  .split(",")
  .map((origin) => origin.trim())
  .filter(Boolean);
if (allowedOrigins.length > 0) {
  app.use(cors({ origin: allowedOrigins, methods: ["GET", "POST"], allowedHeaders: ["Authorization", "Content-Type"] }));
}

const projectId = (process.env.FIREBASE_PROJECT_ID || "").trim();
const databaseId = (process.env.FIRESTORE_DATABASE_ID || "").trim();
const webApiKey = (process.env.FIREBASE_WEB_API_KEY || "").trim();
const validDatabaseId = databaseId === "(default)" || /^[A-Za-z0-9_-]{1,63}$/.test(databaseId);
const firestoreBase = projectId && validDatabaseId
  ? `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/databases/${databaseId}/documents`
  : "";

interface AuthedRequest extends Request {
  uid?: string;
  idToken?: string;
}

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

async function firebaseFetch(path: string, idToken: string): Promise<any> {
  const response = await fetch(`${firestoreBase}/${path}`, {
    headers: {
      Authorization: `Bearer ${idToken}`,
      "Content-Type": "application/json",
    },
    signal: AbortSignal.timeout(10_000),
  });
  const body = await response.json().catch(() => ({}));
  if (!response.ok) {
    const error = new Error(body?.error?.message || `Firestore request failed (${response.status})`);
    (error as Error & { status?: number }).status = response.status;
    throw error;
  }
  return body;
}

async function requireFirebaseAuth(
  req: AuthedRequest,
  res: Response,
  next: NextFunction
): Promise<void> {
  const header = req.headers.authorization || "";
  const idToken = header.startsWith("Bearer ") ? header.slice(7).trim() : "";
  if (!idToken) {
    res.status(401).json({ error: "Missing Authorization Bearer token" });
    return;
  }
  if (!projectId || !validDatabaseId || !webApiKey) {
    res.status(503).json({ error: "Firebase REST authentication is not configured" });
    return;
  }

  try {
    const response = await fetch(
      `https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${encodeURIComponent(webApiKey)}`,
      {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ idToken }),
        signal: AbortSignal.timeout(10_000),
      }
    );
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
  res.set("Cache-Control", "no-store");
  res.json({
    status: "ok",
    service: "nadi-el-fan-backend",
    firebaseConfigured: Boolean(projectId && validDatabaseId && webApiKey),
    agoraConfigured: Boolean(process.env.AGORA_APP_ID && process.env.AGORA_APP_CERTIFICATE),
  });
});

/**
 * The Android client joins Agora with UID 0. The server fixes that UID rather
 * than accepting a caller-selected Agora identity.
 */
app.get("/api/agora/token", requireFirebaseAuth, async (req: AuthedRequest, res) => {
  try {
    const uid = req.uid!;
    const idToken = req.idToken!;
    const channel = String(req.query.channel || "").trim();

    if (!/^[A-Za-z0-9_-]{1,64}$/.test(channel)) {
      res.status(400).json({ error: "Invalid channel name" });
      return;
    }
    // Keep the Agora identity in sync with VoiceAudioEngine.joinChannel(..., 0, ...).
    if (req.query.uid !== undefined && String(req.query.uid) !== "0") {
      res.status(400).json({ error: "Agora UID must be 0 for this application" });
      return;
    }

    const appId = (process.env.AGORA_APP_ID || "").trim();
    const appCertificate = (process.env.AGORA_APP_CERTIFICATE || "").trim();
    if (!/^[A-Fa-f0-9]{32}$/.test(appId) || !/^[A-Fa-f0-9]{32}$/.test(appCertificate)) {
      res.status(503).json({ error: "Agora credentials are not configured on the server" });
      return;
    }

    const roomDoc = await firebaseFetch(`rooms/${encodeURIComponent(channel)}`, idToken);
    if (!roomDoc.name) {
      res.status(404).json({ error: "Voice room not found" });
      return;
    }

    let participantDoc: any;
    try {
      participantDoc = await firebaseFetch(
        `rooms/${encodeURIComponent(channel)}/participants/${encodeURIComponent(uid)}`,
        idToken
      );
    } catch (error) {
      const status = Number((error as Error & { status?: number })?.status);
      if (status === 403 || status === 404) {
        res.status(403).json({ error: "Join the room before requesting an audio token" });
        return;
      }
      throw error;
    }
    if (!participantDoc.name) {
      res.status(403).json({ error: "Join the room before requesting an audio token" });
      return;
    }

    const room = documentData(roomDoc);
    const participant = documentData(participantDoc);

    if (participant.userId !== uid || participant.roomOwnerId !== room.ownerId) {
      res.status(403).json({ error: "Room participant identity does not match the signed-in account" });
      return;
    }
    const memberUids: string[] = Array.isArray(room.memberUids) ? room.memberUids : [];
    if (room.visibility === "PRIVATE" && room.ownerId !== uid && !memberUids.includes(uid)) {
      res.status(403).json({ error: "This private room requires an owner invitation" });
      return;
    }
    if (room.active !== true) {
      res.status(403).json({ error: "This voice room is closed" });
      return;
    }
    const bannedUids: string[] = Array.isArray(room.bannedUids) ? room.bannedUids : [];
    if (bannedUids.includes(uid)) {
      res.status(403).json({ error: "You are banned from this voice room" });
      return;
    }

    // A role alone is not enough: publishing requires a real speaker seat.
    const participantRole = String(participant.role || "").toUpperCase();
    const seatIndex = participant.seatIndex;
    const roomAdmins: string[] = Array.isArray(room.adminUids) ? room.adminUids : [];
    const validSeat = typeof seatIndex === "number" &&
      Number.isInteger(seatIndex) && seatIndex >= 0 &&
      seatIndex < Number(room.seatCount || 0);
    const canPublish =
      (participantRole === "HOST" && room.ownerId === uid && validSeat) ||
      (participantRole === "ADMIN" && roomAdmins.includes(uid) && validSeat) ||
      (participantRole === "SPEAKER" && validSeat);

    const expireSeconds = 300;
    const privilegeExpiredTs = Math.floor(Date.now() / 1000) + expireSeconds;
    const token = RtcTokenBuilder.buildTokenWithUid(
      appId,
      appCertificate,
      channel,
      0,
      canPublish ? RtcRole.PUBLISHER : RtcRole.SUBSCRIBER,
      expireSeconds,
      privilegeExpiredTs
    );

    res.set("Cache-Control", "no-store");
    res.json({ token, channel, uid: 0, expiresIn: expireSeconds, canPublish });
  } catch (error: unknown) {
    const status = Number((error as Error & { status?: number })?.status);
    if (status === 403 || status === 404) {
      res.status(status).json({ error: status === 404 ? "Voice room not found" : "You are not authorized to access this room" });
      return;
    }
    console.error("Agora token generation failed", error);
    res.status(502).json({ error: "Unable to verify room membership with Firestore" });
  }
});

const searchRateLimitMap = new Map<string, { count: number; resetAt: number }>();

function stringFilter(field: string, value: string) {
  return {
    fieldFilter: {
      field: { fieldPath: field },
      op: "EQUAL",
      value: { stringValue: value },
    },
  };
}

app.get("/api/users/search", requireFirebaseAuth, async (req: AuthedRequest, res) => {
  const uid = req.uid!;
  const now = Date.now();

  if (searchRateLimitMap.size > 10_000) {
    for (const [key, value] of searchRateLimitMap) {
      if (value.resetAt <= now) searchRateLimitMap.delete(key);
    }
  }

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
    const responses = await Promise.all(
      queries.map((value, index) => {
        const field = index === 0 ? "publicId" : "usernameLower";
        const structuredQuery = {
          from: [{ collectionId: "profiles" }],
          where: {
            compositeFilter: {
              op: "AND",
              filters: [
                stringFilter("visibility", "PUBLIC"),
                stringFilter(field, value),
              ],
            },
          },
          limit: 5,
        };

        return fetch(`${firestoreBase}:runQuery`, {
          method: "POST",
          headers: {
            Authorization: `Bearer ${req.idToken}`,
            "Content-Type": "application/json",
          },
          body: JSON.stringify({ structuredQuery }),
          signal: AbortSignal.timeout(10_000),
        }).then(async (response) => {
          const body = await response.json().catch(() => []);
          if (!response.ok) throw new Error(body?.error?.message || "Profile search failed");
          return body;
        });
      })
    );

    const seen = new Set<string>();
    const results: Array<Record<string, unknown>> = [];
    for (const rows of responses) {
      for (const row of rows) {
        const doc = row.document;
        if (!doc?.name) continue;
        const data = documentData(doc);
        const userId = String(data.userId || doc.name.split("/").pop());
        if (userId === uid || seen.has(userId)) continue;
        seen.add(userId);
        results.push({
          userId,
          publicId: data.publicId || "",
          username: data.username || "",
          avatarUrl: data.avatarUrl || "",
          level: Number(data.level || 1),
          membershipTier: data.membershipTier || "STANDARD",
          online: Boolean(data.online),
        });
      }
    }

    res.set("Cache-Control", "no-store");
    res.json({ results });
  } catch (error) {
    console.error("Profile search failed", error);
    res.status(502).json({ error: "Unable to search profiles with Firestore" });
  }
});

const port = Number(process.env.PORT || 8080);
app.listen(port, () => {
  console.log(`NADI EL FAN backend listening on port ${port}`);
});
