const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("profiles").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauth.collection("rooms").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("wallets").doc(ALICE_UID).get());
});

test("User account (PII) is strictly isolated to owner", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      publicId: "NF100001",
      language: "en",
      darkMode: true,
      notifyFriendRequests: true,
      notifyMessages: true,
      notifyRooms: true,
      notifyGifts: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot read or update Alice's private account
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ language: "ar", updatedAt: pastDate() }));

  // Alice can update language and notification preferences
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      language: "ar",
      notifyGifts: false,
      updatedAt: pastDate(),
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      language: "en",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Public profile creation, filtered query, and anti-escalation update", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Cannot create profile with forged level or extra id field
  await assertFails(
    alice.collection("profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      publicId: "NF100001",
      username: "Alice",
      usernameLower: "alice",
      level: 99,
      xp: 0,
      membershipTier: "STANDARD",
      followersCount: 0,
      followingCount: 0,
      friendsCount: 0,
      giftsReceivedCount: 0,
      achievements: [],
      online: true,
      visibility: "PUBLIC",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      publicId: "NF100001",
      username: "Alice Royal",
      usernameLower: "alice royal",
      bio: "Music lover",
      level: 1,
      xp: 0,
      membershipTier: "STANDARD",
      followersCount: 0,
      followingCount: 0,
      friendsCount: 0,
      giftsReceivedCount: 0,
      achievements: ["FIRST_VOICE"],
      online: true,
      visibility: "PUBLIC",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bulk/unbounded directory listing fails; bounded exact lookup succeeds
  await assertFails(bob.collection("profiles").where("visibility", "==", "PUBLIC").get());
  await assertFails(bob.collection("profiles").where("visibility", "==", "PUBLIC").limit(20).get());
  await assertFails(bob.collection("profiles").get());
  await assertSucceeds(
    bob.collection("profiles")
      .where("visibility", "==", "PUBLIC")
      .where("publicId", "==", "NF100001")
      .limit(5)
      .get()
  );
  await assertSucceeds(
    bob.collection("profiles")
      .where("visibility", "==", "PUBLIC")
      .where("usernameLower", "==", "alice royal")
      .limit(5)
      .get()
  );

  // Owner cannot directly edit level
  await assertFails(
    alice.collection("profiles").doc(ALICE_UID).update({
      level: 50,
      updatedAt: pastDate(),
    })
  );

  // XP and gift counters cannot be fabricated without a matching atomic gift transaction.
  await assertFails(
    alice.collection("profiles").doc(ALICE_UID).update({
      giftsReceivedCount: 1,
      xp: 500,
      level: 1,
      membershipTier: "STANDARD",
      lastGiftTransferId: "missing_tx",
      updatedAt: pastDate(),
    })
  );

  // Owner can edit bio and visibility
  await assertSucceeds(
    alice.collection("profiles").doc(ALICE_UID).update({
      bio: "Oud & jazz nights",
      updatedAt: pastDate(),
    })
  );
});

test("Wallet prevents arbitrary coin inflation and records immutable transactions", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Cannot initialize wallet with arbitrary coins
  await assertFails(
    alice.collection("wallets").doc(ALICE_UID).set({
      userId: ALICE_UID,
      coins: 999999,
      totalSpent: 0,
      totalEarned: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("wallets").doc(ALICE_UID).set({
      userId: ALICE_UID,
      coins: 12500,
      totalSpent: 0,
      totalEarned: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    bob.collection("wallets").doc(BOB_UID).set({
      userId: BOB_UID,
      coins: 12500,
      totalSpent: 0,
      totalEarned: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice cannot self-inflate coins
  await assertFails(
    alice.collection("wallets").doc(ALICE_UID).update({
      coins: 20000,
      updatedAt: pastDate(),
    })
  );

  // Neither side of a gift can be updated independently.
  await assertFails(
    alice.collection("wallets").doc(BOB_UID).update({
      coins: 13000,
      totalEarned: 500,
      updatedAt: pastDate(),
    })
  );
  await assertFails(
    alice.collection("wallets").doc(ALICE_UID).update({
      coins: 12000,
      totalSpent: 500,
      updatedAt: pastDate(),
    })
  );

  // A gift succeeds only as one atomic debit + credit + immutable ledger write.
  const giftBatch = alice.batch();
  giftBatch.update(alice.collection("wallets").doc(ALICE_UID), {
    coins: 12000,
    totalSpent: 500,
    lastTransferId: "tx_1",
    lastTransferRecipientId: BOB_UID,
    updatedAt: pastDate(),
  });
  giftBatch.update(alice.collection("wallets").doc(BOB_UID), {
    coins: 13000,
    totalEarned: 500,
    lastTransferId: "tx_1",
    lastTransferSenderId: ALICE_UID,
    updatedAt: pastDate(),
  });
  giftBatch.set(alice.collection("transactions").doc("tx_1"), {
    senderId: ALICE_UID,
    senderName: "Alice",
    recipientId: BOB_UID,
    recipientName: "Bob",
    giftId: "diamond",
    giftName: "Diamond",
    amount: 500,
    type: "GIFT_SENT",
    participantUids: [ALICE_UID, BOB_UID],
    createdAt: pastDate(),
  });
  await assertSucceeds(giftBatch.commit());

  // Charlie cannot read Alice/Bob's transaction
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  await assertFails(charlie.collection("transactions").doc("tx_1").get());
  await assertSucceeds(
    alice.collection("transactions").where("participantUids", "array-contains", ALICE_UID).get()
  );
});

test("Voice rooms enforce host/admin roles, speaker promotion, and bans", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    alice.collection("rooms").doc("room_1").set({
      ownerId: ALICE_UID,
      ownerName: "Alice",
      title: "Music Vibes",
      category: "Music",
      announcement: "Welcome everyone!",
      visibility: "PUBLIC",
      passwordProtected: false,
      seatCount: 8,
      participantCount: 1,
      active: true,
      memberUids: [ALICE_UID],
      adminUids: [ALICE_UID],
      bannedUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice joins as HOST
  await assertSucceeds(
    alice.collection("rooms").doc("room_1").collection("participants").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "Alice",
      publicId: "NF100001",
      role: "HOST",
      seatIndex: 0,
      muted: false,
      speaking: false,
      handRaised: false,
      roomOwnerId: ALICE_UID,
      roomAdminUids: [ALICE_UID],
      joinedAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot join directly as HOST or SPEAKER
  await assertFails(
    bob.collection("rooms").doc("room_1").collection("participants").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "Bob",
      publicId: "NF100002",
      role: "SPEAKER",
      seatIndex: 1,
      muted: false,
      speaking: false,
      handRaised: false,
      roomOwnerId: ALICE_UID,
      roomAdminUids: [ALICE_UID],
      joinedAt: ts,
      updatedAt: ts,
    })
  );

  // Bob joins as LISTENER and raises hand
  await assertSucceeds(
    bob.collection("rooms").doc("room_1").collection("participants").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "Bob",
      publicId: "NF100002",
      role: "LISTENER",
      seatIndex: -1,
      muted: true,
      speaking: false,
      handRaised: false,
      roomOwnerId: ALICE_UID,
      roomAdminUids: [ALICE_UID],
      joinedAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    bob.collection("rooms").doc("room_1").collection("participants").doc(BOB_UID).update({
      handRaised: true,
      updatedAt: pastDate(),
    })
  );

  // Bob cannot self-promote to SPEAKER
  await assertFails(
    bob.collection("rooms").doc("room_1").collection("participants").doc(BOB_UID).update({
      role: "SPEAKER",
      seatIndex: 1,
      updatedAt: pastDate(),
    })
  );

  // Host (Alice) promotes Bob to SPEAKER seat 1
  await assertSucceeds(
    alice.collection("rooms").doc("room_1").collection("participants").doc(BOB_UID).update({
      role: "SPEAKER",
      seatIndex: 1,
      handRaised: false,
      muted: false,
      updatedAt: pastDate(),
    })
  );

  // Filtered queries work
  await assertSucceeds(
    bob.collection("rooms").doc("room_1").collection("participants").where("roomOwnerId", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    bob.collection("rooms").where("visibility", "==", "PUBLIC").get()
  );
});

test("Private rooms require owner invitations for participant access", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(5000);
  const roomRef = alice.collection("rooms").doc("private_1");

  await assertSucceeds(roomRef.set({
    ownerId: ALICE_UID,
    ownerName: "Alice",
    title: "Private Lounge",
    category: "Music",
    visibility: "PRIVATE",
    passwordProtected: false,
    seatCount: 8,
    participantCount: 1,
    active: true,
    memberUids: [ALICE_UID],
    adminUids: [ALICE_UID],
    bannedUids: [],
    createdAt: ts,
    updatedAt: ts,
  }));

  const bobParticipant = bob.collection("rooms").doc("private_1").collection("participants").doc(BOB_UID);
  await assertFails(bobParticipant.set({
    userId: BOB_UID,
    username: "Bob",
    publicId: "NF100002",
    role: "LISTENER",
    seatIndex: -1,
    muted: true,
    speaking: false,
    handRaised: false,
    roomOwnerId: ALICE_UID,
    roomAdminUids: [ALICE_UID],
    joinedAt: ts,
    updatedAt: ts,
  }));
  await assertFails(bob.collection("rooms").doc("private_1").get());

  // The owner invitation grants room membership, after which participant creation is allowed.
  await assertSucceeds(roomRef.update({
    memberUids: [ALICE_UID, BOB_UID],
    updatedAt: pastDate(),
  }));
  await assertSucceeds(bobParticipant.set({
    userId: BOB_UID,
    username: "Bob",
    publicId: "NF100002",
    role: "LISTENER",
    seatIndex: -1,
    muted: true,
    speaking: false,
    handRaised: false,
    roomOwnerId: ALICE_UID,
    roomAdminUids: [ALICE_UID],
    joinedAt: ts,
    updatedAt: ts,
  }));

  await assertFails(charlie.collection("rooms").doc("private_1").collection("participants").doc(BOB_UID).get());
  await assertFails(
    charlie.collection("rooms").doc("private_1").collection("participants")
      .where("roomOwnerId", "==", ALICE_UID).get()
  );
});

test("Private conversations, groups, friend requests, and notifications isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(5000);

  // Friend request
  await assertSucceeds(
    alice.collection("friend_requests").doc("req_1").set({
      fromUid: ALICE_UID,
      toUid: BOB_UID,
      fromName: "Alice",
      fromPublicId: "NF100001",
      toName: "Bob",
      status: "PENDING",
      participantUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Charlie cannot accept Bob's request
  await assertFails(
    charlie.collection("friend_requests").doc("req_1").update({
      status: "ACCEPTED",
      updatedAt: pastDate(),
    })
  );

  // Bob accepts
  await assertSucceeds(
    bob.collection("friend_requests").doc("req_1").update({
      status: "ACCEPTED",
      updatedAt: pastDate(),
    })
  );

  // Conversation between Alice and Bob
  await assertSucceeds(
    alice.collection("conversations").doc("conv_1").set({
      participantUids: [ALICE_UID, BOB_UID],
      user1Id: ALICE_UID,
      user1Name: "Alice",
      user2Id: BOB_UID,
      user2Name: "Bob",
      lastMessageText: "Salam!",
      lastMessageType: "TEXT",
      lastSenderId: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("conversations").doc("conv_1").collection("messages").doc("m1").set({
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Salam!",
      type: "TEXT",
      audioDurationSec: 0,
      participantUids: [ALICE_UID, BOB_UID],
      readBy: [ALICE_UID],
      deleted: false,
      createdAt: pastDate(),
    })
  );

  // Charlie cannot read Alice & Bob's conversation or messages
  await assertFails(charlie.collection("conversations").doc("conv_1").get());
  await assertFails(
    charlie.collection("conversations").doc("conv_1").collection("messages").doc("m1").get()
  );
  await assertFails(
    charlie.collection("conversations").doc("conv_1").collection("messages").get()
  );
  await assertFails(
    charlie.collection("conversations").doc("conv_1").collection("messages")
      .where("participantUids", "array-contains", ALICE_UID).get()
  );

  // Group chat
  await assertSucceeds(
    alice.collection("groups").doc("grp_1").set({
      name: "Art Club",
      ownerId: ALICE_UID,
      adminUids: [ALICE_UID],
      memberUids: [ALICE_UID, BOB_UID],
      lastMessageText: "Welcome",
      lastSenderName: "Alice",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(charlie.collection("groups").doc("grp_1").get());
  await assertSucceeds(
    bob.collection("groups").where("memberUids", "array-contains", BOB_UID).get()
  );

  // Notification delivery and isolation
  await assertSucceeds(
    alice.collection("notifications").doc("notif_1").set({
      recipientId: BOB_UID,
      senderId: ALICE_UID,
      senderName: "Alice",
      type: "FRIEND_REQUEST",
      title: "New Friend Request",
      body: "Alice sent you a friend request",
      read: false,
      createdAt: pastDate(),
    })
  );
  await assertFails(alice.collection("notifications").doc("notif_1").get());
  await assertSucceeds(bob.collection("notifications").where("recipientId", "==", BOB_UID).get());
  await assertSucceeds(bob.collection("notifications").doc("notif_1").update({ read: true }));

  // Blocked user isolation
  await assertSucceeds(
    alice.collection("blocked_users").doc(`${ALICE_UID}_${CHARLIE_UID}`).set({
      blockerId: ALICE_UID,
      blockedId: CHARLIE_UID,
      blockedName: "Charlie",
      createdAt: pastDate(),
    })
  );
  await assertFails(
    charlie.collection("blocked_users").doc(`${ALICE_UID}_${CHARLIE_UID}`).delete()
  );
});
