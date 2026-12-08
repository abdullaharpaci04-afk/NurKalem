const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const MALLORY_UID = "mallory_uid_003";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validNotePayload(ownerId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId,
    ownerName: "Abdullah",
    title: "Birinci Söz Mütalaası",
    content: "Bismillah her hayrın başıdır.",
    encrypted: false,
    folderId: "",
    tags: ["Risale-i Nur", "Sözler"],
    collaboratorIds: [ownerId],
    collaboratorNames: ["Abdullah"],
    shareCode: "",
    risaleBook: "Sözler",
    risaleSection: "Birinci Söz",
    risalePage: "11",
    risaleQuote: "Bismillah her hayrın başıdır.",
    handwritingJson: "",
    ocrText: "",
    pdfUri: "",
    pdfAnnotationsJson: "",
    audioDurationSec: 0,
    pinned: false,
    reminderAtMillis: 0,
    lastEditedBy: "Abdullah",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("notes").where("collaboratorIds", "array-contains", ALICE_UID).get());
  await assertFails(unauth.collection("notes").doc("note_1").set(validNotePayload(ALICE_UID)));
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("folders").get());
  await assertFails(unauth.collection("share_invites").doc("NK123456").get());
});

test("User folders & notifications: strict per-user isolation and schema bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Empty subcollection list succeeds for owner, fails for other user
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("folders").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("folders").get());

  // Valid folder create & partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("folders").doc("folder_1").set({
      name: "Külliyat Dersleri",
      parentFolderId: "",
      colorHex: "#125B50",
      iconKey: "book",
      sortOrder: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("folders").doc("folder_1").update({
      name: "Sözler Dersleri",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("folders").doc("folder_2").set({
      name: "Ghost",
      parentFolderId: "",
      colorHex: "#125B50",
      iconKey: "book",
      sortOrder: 1,
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid notification create & mark read
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").set({
      title: "Akşam Okuması",
      message: "Birinci Söz notlarını gözden geçir.",
      category: "RISALE",
      noteId: "note_1",
      scheduledAtMillis: Date.now() + 3600000,
      read: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").update({
      read: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").get());
});

test("Notes: owner create/update/query succeed; unfiltered query, id field, and cross-user access fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const malloryDb = testEnv.authenticatedContext(MALLORY_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("notes").doc("note_alpha").set(validNotePayload(ALICE_UID))
  );

  // Scoped Kotlin query succeeds; unfiltered query fails
  await assertSucceeds(
    aliceDb.collection("notes").where("collaboratorIds", "array-contains", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("notes").get());

  // Reject embedded @DocumentId `id` field
  await assertFails(
    aliceDb.collection("notes").doc("note_bad").set(validNotePayload(ALICE_UID, { id: "note_bad" }))
  );

  // Reject future timestamp spoofing
  await assertFails(
    aliceDb.collection("notes").doc("note_future").set(
      validNotePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Owner partial update succeeds; immutable createdAt mutation fails
  await assertSucceeds(
    aliceDb.collection("notes").doc("note_alpha").update({
      title: "Birinci Söz - Güncel",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("notes").doc("note_alpha").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Non-collaborator cannot read or update
  await assertFails(malloryDb.collection("notes").doc("note_alpha").get());
  await assertFails(
    malloryDb.collection("notes").doc("note_alpha").update({
      title: "Hijack",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Collaboration flow: share_invites capability code lets Bob join and co-edit while blocking privilege escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates note with shareCode and creates share_invite
  await assertSucceeds(
    aliceDb.collection("notes").doc("note_shared").set(validNotePayload(ALICE_UID, { shareCode: "NK7X2M9P" }))
  );
  await assertSucceeds(
    aliceDb.collection("share_invites").doc("NK7X2M9P").set({
      noteId: "note_shared",
      ownerId: ALICE_UID,
      noteTitle: "Birinci Söz Mütalaası",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Share invites cannot be listed (prevents scraping)
  await assertFails(bobDb.collection("share_invites").get());
  // Direct get by secret code succeeds
  await assertSucceeds(bobDb.collection("share_invites").doc("NK7X2M9P").get());

  // Bob joins note via Tier 3 join rule
  await assertSucceeds(
    bobDb.collection("notes").doc("note_shared").update({
      collaboratorIds: [ALICE_UID, BOB_UID],
      collaboratorNames: ["Abdullah", "Mehmet"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob can now read, live-edit content, and append a revision
  await assertSucceeds(bobDb.collection("notes").doc("note_shared").get());
  await assertSucceeds(
    bobDb.collection("notes").doc("note_shared").update({
      content: "Ortak mütalaa notu eklendi.",
      lastEditedBy: "Mehmet",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    bobDb.collection("notes").doc("note_shared").collection("revisions").doc("rev_1").set({
      authorId: BOB_UID,
      authorName: "Mehmet",
      summary: "Mütalaa metni güncellendi",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    bobDb.collection("notes").doc("note_shared").collection("revisions")
      .where("memberUids", "array-contains", BOB_UID).get()
  );

  // Bob CANNOT change ownerId, shareCode, encrypted flag, or delete the note
  await assertFails(
    bobDb.collection("notes").doc("note_shared").update({
      encrypted: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(bobDb.collection("notes").doc("note_shared").delete());
});
