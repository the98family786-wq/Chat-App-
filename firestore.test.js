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
const EVE_UID = "eve_uid_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated users are denied access across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("chats").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauth.collection("statuses").where("visibleToUids", "array-contains", ALICE_UID).get());
  await assertFails(unauth.collection("calls").where("participantUids", "array-contains", ALICE_UID).get());
});

test("User profile, private PII isolation, and lookup index rules", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      the98Id: "THE98-1001",
      username: "alice98",
      displayName: "Alice Khan",
      about: "Hey there! Using THE98 CHAT.",
      online: true,
      privacyLastSeen: "EVERYONE",
      privacyPhoto: "EVERYONE",
      privacyAbout: "EVERYONE",
      privacyStatus: "CONTACTS",
      readReceiptsEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Private PII doc
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("private").doc("info").set({
      userId: ALICE_UID,
      phoneNumber: "+919876543210",
      email: "alice@example.com",
      appLockEnabled: false,
      biometricEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can get Alice's public profile, NOT Bob writing Alice's profile, NOT Bob reading Alice's private PII
  await assertSucceeds(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("private").doc("info").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: now }));

  // Unfiltered list on /users fails
  await assertFails(bob.collection("users").get());
  // Filtered own-user list succeeds
  await assertSucceeds(alice.collection("users").where("userId", "==", ALICE_UID).get());

  // Shadow field rejected on profile create
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      the98Id: "THE98-1002",
      username: "bob98",
      displayName: "Bob",
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Future timestamp rejected
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      the98Id: "THE98-1002",
      username: "bob98",
      displayName: "Bob",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );
});

test("Chats & messages: member isolation, denormalized auth, and partial updates", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const eve = testEnv.authenticatedContext(EVE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const chatId = `${ALICE_UID}_${BOB_UID}`;

  await assertSucceeds(
    alice.collection("chats").doc(chatId).set({
      chatType: "DIRECT",
      title: "",
      creatorUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      typingUids: [],
      lastMessageText: "Hello Bob",
      lastMessageType: "TEXT",
      lastMessageSenderUid: ALICE_UID,
      lastMessageStatus: "SENT",
      lastMessageAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Send message in chat
  await assertSucceeds(
    alice.collection("chats").doc(chatId).collection("messages").doc("msg_1").set({
      chatId,
      senderUid: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Hello Bob!",
      status: "SENT",
      deliveredToUids: [],
      readByUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can list chats & messages with memberUids filter
  await assertSucceeds(bob.collection("chats").where("memberUids", "array-contains", BOB_UID).get());
  await assertSucceeds(
    bob.collection("chats").doc(chatId).collection("messages").where("memberUids", "array-contains", BOB_UID).get()
  );

  // Bob can mark message as READ
  await assertSucceeds(
    bob.collection("chats").doc(chatId).collection("messages").doc("msg_1").update({
      status: "READ",
      readByUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot edit Alice's message text
  await assertFails(
    bob.collection("chats").doc(chatId).collection("messages").doc("msg_1").update({
      text: "Tampered text",
      edited: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice CAN edit her own message text
  await assertSucceeds(
    alice.collection("chats").doc(chatId).collection("messages").doc("msg_1").update({
      text: "Hello Bob! (edited)",
      edited: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Eve (non-member) cannot read chat or messages
  await assertFails(eve.collection("chats").doc(chatId).get());
  await assertFails(eve.collection("chats").doc(chatId).collection("messages").doc("msg_1").get());
  await assertFails(eve.collection("chats").doc(chatId).collection("messages").get());
  await assertFails(eve.collection("chats").get());
});

test("Statuses, friend requests, calls, and ICE candidates isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const eve = testEnv.authenticatedContext(EVE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Friend request
  await assertSucceeds(
    alice.collection("friend_requests").doc("req_1").set({
      fromUid: ALICE_UID,
      toUid: BOB_UID,
      fromName: "Alice",
      fromUsername: "alice98",
      fromThe98Id: "THE98-1001",
      toName: "Bob",
      status: "PENDING",
      participantUids: [ALICE_UID, BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bob.collection("friend_requests").doc("req_1").update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Terminal state lock: cannot update once ACCEPTED
  await assertFails(
    bob.collection("friend_requests").doc("req_1").update({
      status: "REJECTED",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Status update
  await assertSucceeds(
    alice.collection("statuses").doc("st_1").set({
      ownerUid: ALICE_UID,
      ownerName: "Alice",
      mediaType: "TEXT",
      textContent: "Hello THE98!",
      bgColorHex: "#128C7E",
      visibleToUids: [ALICE_UID, BOB_UID],
      viewerUids: [],
      expiresAtMs: Date.now() + 86400000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(bob.collection("statuses").where("visibleToUids", "array-contains", BOB_UID).get());
  await assertFails(eve.collection("statuses").doc("st_1").get());

  // Call session + ICE candidates
  await assertSucceeds(
    alice.collection("calls").doc("call_1").set({
      callerUid: ALICE_UID,
      calleeUid: BOB_UID,
      callerName: "Alice",
      calleeName: "Bob",
      callType: "VIDEO",
      status: "RINGING",
      participantUids: [ALICE_UID, BOB_UID],
      offerSdp: "v=0...",
      durationSeconds: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("calls").doc("call_1").collection("offerCandidates").doc("cand_1").set({
      senderUid: ALICE_UID,
      participantUids: [ALICE_UID, BOB_UID],
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 UDP 2122252543 192.0.2.1 54400 typ host",
      createdAt: now,
    })
  );
  await assertFails(eve.collection("calls").doc("call_1").get());
});
