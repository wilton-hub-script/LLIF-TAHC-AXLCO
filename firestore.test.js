const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid_01";
const BOB = "bob_uid_02";
const EVE = "eve_uid_03";
const ALICE_CODE = "NX-ALICE1";
const BOB_CODE = "NX-BOB234";
const CHAT_ID = `${ALICE}_${BOB}`;

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = (offsetMs = 5000) => new Date(Date.now() - offsetMs);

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE).get());
  await assertFails(unauth.collection("directory").doc(ALICE_CODE).get());
  await assertFails(unauth.collection("chats").where("participantUids", "array-contains", ALICE).get());
  await assertFails(unauth.collection("friendRequests").where("participantUids", "array-contains", ALICE).get());
  await assertFails(unauth.collection("calls").where("participantUids", "array-contains", ALICE).get());
});

test("User profile is strictly owner-isolated and friendCode is immutable", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      userId: ALICE,
      email: "alice@example.com",
      displayName: "Alice",
      bio: "Hola",
      friendCode: ALICE_CODE,
      avatarColorHex: "#00E5C3",
      photoUrl: "",
      publicKeyB64: "PUBKEY_ALICE",
      onlineStatus: "online",
      lastSeenAt: ts,
      accentTheme: "cyan",
      bubbleStyle: "modern",
      notificationSound: "default",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot read Alice's private profile (PII email protection)
  await assertFails(bobDb.collection("users").doc(ALICE).get());

  // Alice can update allowed fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      displayName: "Alice M.",
      bio: "Disponible",
      updatedAt: pastDate(1000),
    })
  );

  // Alice cannot change immutable friendCode or inject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      friendCode: "NX-HACKED",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
});

test("Directory supports exact get by friendCode but forbids list scraping", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_CODE).set({
      userId: ALICE,
      friendCode: ALICE_CODE,
      displayName: "Alice",
      bio: "E2EE",
      avatarBase64: "",
      avatarColorHex: "#00E5C3",
      photoUrl: "",
      publicKeyB64: "PUBKEY_ALICE",
      onlineStatus: "online",
      lastSeenAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can look up Alice by exact friend code
  await assertSucceeds(bobDb.collection("directory").doc(ALICE_CODE).get());
  // Bob cannot list/scrape directory
  await assertFails(bobDb.collection("directory").get());
  // Bob cannot overwrite Alice's directory card
  await assertFails(
    bobDb.collection("directory").doc(ALICE_CODE).update({
      displayName: "Spoofed",
      updatedAt: pastDate(1000),
    })
  );
});

test("Friend request workflow allows send by Alice and accept by Bob only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("friendRequests").doc(CHAT_ID).set({
      fromUid: ALICE,
      toUid: BOB,
      participantUids: [ALICE, BOB],
      fromName: "Alice",
      fromCode: ALICE_CODE,
      fromAvatarB64: "",
      fromAvatarColor: "#00E5C3",
      fromPhotoUrl: "",
      fromPublicKeyB64: "PUBKEY_A",
      toName: "Bob",
      toCode: BOB_CODE,
      toAvatarB64: "",
      toAvatarColor: "#3B82F6",
      toPhotoUrl: "",
      toPublicKeyB64: "PUBKEY_B",
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Scoped query works for Alice; Eve is denied
  await assertSucceeds(aliceDb.collection("friendRequests").where("participantUids", "array-contains", ALICE).get());
  await assertFails(eveDb.collection("friendRequests").doc(CHAT_ID).get());

  // Alice cannot self-accept her own request
  await assertFails(
    aliceDb.collection("friendRequests").doc(CHAT_ID).update({
      status: "accepted",
      updatedAt: pastDate(1000),
    })
  );

  // Bob can accept
  await assertSucceeds(
    bobDb.collection("friendRequests").doc(CHAT_ID).update({
      status: "accepted",
      toName: "Bob",
      updatedAt: pastDate(1000),
    })
  );
});

test("Chats and messages enforce participant isolation, read receipts, and delete for everyone", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("chats").doc(CHAT_ID).set({
      participantUids: [ALICE, BOB],
      memberA: ALICE,
      memberB: BOB,
      nameA: "Alice",
      nameB: "Bob",
      codeA: ALICE_CODE,
      codeB: BOB_CODE,
      colorA: "#00E5C3",
      colorB: "#3B82F6",
      photoA: "",
      photoB: "",
      pubKeyA: "PUB_A",
      pubKeyB: "PUB_B",
      lastMessageType: "empty",
      lastMessageStatus: "sent",
      lastMessageAt: ts,
      unreadCountA: 0,
      unreadCountB: 0,
      typingA: false,
      typingB: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice sends encrypted message
  const msgRef = aliceDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      participantUids: [ALICE, BOB],
      senderId: ALICE,
      msgType: "text",
      cipherText: "ENCRYPTED_CIPHER",
      iv: "IV_BASE64",
      encryptedFlag: true,
      deliveryStatus: "sent",
      deletedForAll: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Eve cannot read chat or messages
  await assertFails(eveDb.collection("chats").doc(CHAT_ID).get());
  await assertFails(
    eveDb.collection("chats").doc(CHAT_ID).collection("messages").where("participantUids", "array-contains", EVE).get()
  );

  // Alice cannot forge a read receipt on her own sent message
  await assertFails(
    msgRef.update({ deliveryStatus: "read", updatedAt: pastDate(1000) })
  );

  // Bob can mark Alice's message as read (double blue check)
  await assertSucceeds(
    bobDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_1").update({
      deliveryStatus: "read",
      updatedAt: pastDate(1000),
    })
  );

  // Alice can delete for everyone (clears encrypted payload for both)
  await assertSucceeds(
    msgRef.update({
      deletedForAll: true,
      cipherText: "",
      iv: "",
      mediaCipherB64: "",
      mediaIv: "",
      mediaName: "",
      mediaChunks: 0,
      updatedAt: pastDate(500),
    })
  );
});

test("Call sessions enforce participant access and terminal state locking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      participantUids: [ALICE, BOB],
      callerId: ALICE,
      calleeId: BOB,
      callerName: "Alice",
      callerCode: ALICE_CODE,
      calleeName: "Bob",
      calleeCode: BOB_CODE,
      chatId: CHAT_ID,
      callType: "video",
      status: "ringing",
      qualityMode: "hd",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(eveDb.collection("calls").doc("call_1").get());
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "accepted",
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ended",
      updatedAt: pastDate(1000),
    })
  );
  // Once ended, cannot reopen
  await assertFails(
    bobDb.collection("calls").doc("call_1").update({
      status: "accepted",
      updatedAt: pastDate(500),
    })
  );
});
