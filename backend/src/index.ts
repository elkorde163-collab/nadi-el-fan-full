import "dotenv/config";
import express, { Request, Response, NextFunction } from "express";
import cors from "cors";
import helmet from "helmet";
import admin from "firebase-admin";
import { getFirestore, FieldValue } from "firebase-admin/firestore";
import { RtcTokenBuilder, RtcRole } from "agora-token";

admin.initializeApp({
  credential: admin.credential.applicationDefault(),
});

const databaseId =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-nadielfa-c3248476-24be-486c-b534-6fdf48efe20b";
const db = getFirestore(databaseId);

const app = express();
app.use(helmet());
app.use(cors());
app.use(express.json());

interface AuthedRequest extends Request {
  uid?: string;
}

async function requireFirebaseAuth(
  req: AuthedRequest,
  res: Response,
  next: NextFunction
): Promise<void> {
  const header = req.headers.authorization || "";
  if (!header.startsWith("Bearer ")) {
    res.status(401).json({ error: "Missing Authorization Bearer token" });
    return;
  }
  const idToken = header.slice("Bearer ".length).trim();
  try {
    const decoded = await admin.auth().verifyIdToken(idToken);
    req.uid = decoded.uid;
    next();
  } catch {
    res.status(401).json({ error: "Invalid Firebase ID token" });
  }
}

app.get("/health", (_req, res) => {
  res.json({ status: "ok", service: "nadi-el-fan-backend" });
});

/**
 * Generates an Agora RTC token for a verified voice room participant.
 */
app.get("/api/agora/token", requireFirebaseAuth, async (req: AuthedRequest, res) => {
  const channel = String(req.query.channel || "").trim();
  const uidNum = Number(req.query.uid || 0);
  const roleParam = String(req.query.role || "audience").toLowerCase();

  if (!channel) {
    res.status(400).json({ error: "Missing channel parameter" });
    return;
  }

  const appId = process.env.AGORA_APP_ID || "";
  const appCertificate = process.env.AGORA_APP_CERTIFICATE || "";
  if (!appId || !appCertificate || appId.startsWith("YOUR_")) {
    res.status(503).json({ error: "Agora credentials are not configured on the server" });
    return;
  }

  let roomSnap = await db.collection("rooms").doc(channel).get();
  if (!roomSnap.exists) {
    roomSnap = await db.collection("voice_rooms").doc(channel).get();
  }
  if (!roomSnap.exists) {
    res.status(404).json({ error: "Voice room not found" });
    return;
  }

  const roomData = roomSnap.data() || {};
  const bannedUids: string[] = Array.isArray(roomData.bannedUids) ? roomData.bannedUids : [];
  if (req.uid && bannedUids.includes(req.uid)) {
    res.status(403).json({ error: "You are banned from this voice room" });
    return;
  }

  const role =
    roleParam === "broadcaster" || roomData.ownerId === req.uid
      ? RtcRole.PUBLISHER
      : RtcRole.SUBSCRIBER;
  const expireSeconds = 3600;
  const privilegeExpiredTs = Math.floor(Date.now() / 1000) + expireSeconds;

  const token = RtcTokenBuilder.buildTokenWithUid(
    appId,
    appCertificate,
    channel,
    Number.isFinite(uidNum) ? uidNum : 0,
    role,
    expireSeconds,
    privilegeExpiredTs
  );

  res.json({ token, channel, expiresIn: expireSeconds });
});

const searchRateLimitMap = new Map<string, { count: number; resetAt: number }>();

/**
 * Exact user search by unique publicId (e.g. NF123456) or exact username.
 * Never returns bulk directories or random account suggestions.
 */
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
  if (rawQuery.length < 2) {
    res.status(400).json({ error: "Provide an exact Public ID or exact username." });
    return;
  }

  const upper = rawQuery.toUpperCase();
  const lower = rawQuery.toLowerCase();

  try {
    const [byIdSnap, byNameSnap] = await Promise.all([
      db
        .collection("profiles")
        .where("visibility", "==", "PUBLIC")
        .where("publicId", "==", upper)
        .limit(5)
        .get(),
      db
        .collection("profiles")
        .where("visibility", "==", "PUBLIC")
        .where("usernameLower", "==", lower)
        .limit(5)
        .get(),
    ]);

    const seen = new Set<string>();
    const results: Array<Record<string, unknown>> = [];
    for (const doc of [...byIdSnap.docs, ...byNameSnap.docs]) {
      if (doc.id === uid || seen.has(doc.id)) continue;
      seen.add(doc.id);
      const d = doc.data();
      results.push({
        userId: d.userId || doc.id,
        publicId: d.publicId || "",
        username: d.username || "",
        avatarUrl: d.avatarUrl || "",
        level: Number(d.level || 1),
        membershipTier: d.membershipTier || "STANDARD",
        online: Boolean(d.online),
      });
    }

    res.json({ results });
  } catch (err: unknown) {
    const message = err instanceof Error ? err.message : "Search failed";
    res.status(500).json({ error: message });
  }
});

/**
 * Server-authoritative virtual gift transfer between wallets.
 */
app.post("/api/gifts/send", requireFirebaseAuth, async (req: AuthedRequest, res) => {
  const senderId = req.uid!;
  const { recipientId, giftId, giftName, costCoins } = req.body || {};

  if (!recipientId || typeof costCoins !== "number" || costCoins <= 0) {
    res.status(400).json({ error: "Invalid gift transfer payload" });
    return;
  }
  if (recipientId === senderId) {
    res.status(400).json({ error: "Cannot send a gift to yourself" });
    return;
  }

  try {
    await db.runTransaction(async (tx) => {
      const senderWalletRef = db.collection("wallets").doc(senderId);
      const recipientWalletRef = db.collection("wallets").doc(String(recipientId));
      const senderSnap = await tx.get(senderWalletRef);
      const currentCoins = Number(senderSnap.data()?.coins || 0);
      if (currentCoins < costCoins) {
        throw new Error("Insufficient test coins balance");
      }

      tx.update(senderWalletRef, {
        coins: FieldValue.increment(-costCoins),
        totalSpent: FieldValue.increment(costCoins),
        updatedAt: FieldValue.serverTimestamp(),
      });
      tx.set(
        recipientWalletRef,
        {
          userId: String(recipientId),
          coins: FieldValue.increment(costCoins),
          totalEarned: FieldValue.increment(costCoins),
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    });

    res.json({ ok: true, giftId, giftName, costCoins });
  } catch (err: unknown) {
    const message = err instanceof Error ? err.message : "Gift transaction failed";
    res.status(400).json({ error: message });
  }
});

const port = Number(process.env.PORT || 8080);
app.listen(port, () => {
  console.log(`NADI EL FAN backend listening on port ${port}`);
});
