const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

const serverTimestamp = () => new Date(Date.now() - 1000);

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";
const ADMIN_UID = "admin_uid_chandra";
const ADMIN_EMAIL = "chndra3735@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid) {
  return {
    userId: uid,
    displayName: "Aarav Sharma",
    handle: "aarav_up55",
    avatarUrl: "https://example.supabase.co/storage/v1/object/public/swarroom-media/dp/avatar.jpg",
    bio: "Live voice host",
    gender: "male",
    clubTag: "UP55",
    coins: 500,
    hp: 1500,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
}

function validRoomPayload(ownerId, isPublic = true) {
  return {
    ownerId,
    ownerName: "Aarav",
    ownerAvatarUrl: "",
    title: "Cricket & Chill",
    roomCode: "884512",
    category: "लोकप्रिय",
    coverUrl: "",
    backgroundTheme: "stadium",
    clubTag: "UP55",
    welcomeNotice: "SwarRoom में स्वागत है!",
    seatCount: 20,
    listenerCount: 1,
    isLive: true,
    isPublic,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

// 1. Unauthenticated bounds
test("Unauthenticated user cannot read rooms or users", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("rooms").where("isPublic", "==", true).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
});

// 2. User profile CRUD & cross-user isolation
test("User can create and update own profile, cannot modify another user profile or inject ghost field", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));

  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      ...validUserPayload(ALICE_UID),
      isAdmin: true,
    })
  );

  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: serverTimestamp() })
  );

  await assertSucceeds(alice.collection("users").where("userId", "==", ALICE_UID).get());
  await assertFails(alice.collection("users").get());
});

// 3. Rooms & Seats
test("Room owner creates room + seat in batch; Bob can query public rooms and claim unlocked seat", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  const roomRef = alice.collection("rooms").doc("room_101");
  const seatRef = roomRef.collection("seats").doc("seat_1");
  const batch = alice.batch();
  batch.set(roomRef, validRoomPayload(ALICE_UID, true));
  batch.set(seatRef, {
    roomId: "room_101",
    roomOwnerId: ALICE_UID,
    isRoomPublic: true,
    seatIndex: 1,
    occupantUid: "",
    occupantName: "",
    occupantAvatarUrl: "",
    isLocked: false,
    isMuted: false,
    isSpeaking: false,
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(batch.commit());

  await assertSucceeds(bob.collection("rooms").where("isPublic", "==", true).get());
  await alice.collection("rooms").doc("room_private").set(validRoomPayload(ALICE_UID, false));
  await assertFails(bob.collection("rooms").get());
  await assertFails(bob.collection("rooms").doc("room_private").get());

  await assertSucceeds(
    bob.collection("rooms").doc("room_101").collection("seats").doc("seat_1").update({
      occupantUid: BOB_UID,
      occupantName: "Bob",
      occupantAvatarUrl: "",
      isMuted: false,
      isSpeaking: false,
      updatedAt: serverTimestamp(),
    })
  );

  await assertFails(
    bob.collection("rooms").doc("room_101").collection("seats").doc("seat_1").update({
      isLocked: true,
      updatedAt: serverTimestamp(),
    })
  );
});

// 4. Admin-only Emoji & Gift Catalog + Email Spoof Protection + Global Gift Events
test("Only verified admin Gmail can add emojis & gifts; all signed-in users can read & broadcast gift_events", async () => {
  const verifiedAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const spoofedAdmin = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  const bob = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();

  const emojiPayload = {
    createdByUid: ADMIN_UID,
    label: "रॉयल फायर",
    category: "ट्रेंडिंग",
    symbol: "🔥",
    imageUrl: "",
    isActive: true,
    createdAt: serverTimestamp(),
  };

  // Spoofed unverified admin & normal user must be denied
  await assertFails(spoofedAdmin.collection("emoji_catalog").doc("emo_1").set({ ...emojiPayload, createdByUid: "spoof_uid" }));
  await assertFails(bob.collection("emoji_catalog").doc("emo_2").set({ ...emojiPayload, createdByUid: BOB_UID }));

  // Verified admin succeeds
  await assertSucceeds(verifiedAdmin.collection("emoji_catalog").doc("emo_1").set(emojiPayload));

  // Admin creates full-screen video gift
  const giftPayload = {
    createdByUid: ADMIN_UID,
    name: "शाही ड्रैगन वीडियो",
    category: "वीडियो VIP",
    emoji: "🐉",
    thumbnailUrl: "",
    mediaUrl: "https://proj.supabase.co/storage/v1/object/public/swarroom-media/gifts/dragon.mp4",
    mediaType: "video",
    coinCost: 500,
    isActive: true,
    createdAt: serverTimestamp(),
  };
  await assertFails(bob.collection("gift_catalog").doc("gift_1").set({ ...giftPayload, createdByUid: BOB_UID }));
  await assertSucceeds(verifiedAdmin.collection("gift_catalog").doc("gift_1").set(giftPayload));
  await assertSucceeds(
    verifiedAdmin.collection("gift_catalog").doc("gift_high").set({
      ...giftPayload,
      name: "मेगा रॉकेट बूस्ट",
      coinCost: 5000000,
    })
  );

  // All signed-in users can read active catalog items
  await assertSucceeds(bob.collection("emoji_catalog").where("isActive", "==", true).get());
  await assertSucceeds(bob.collection("gift_catalog").where("isActive", "==", true).get());

  // Bob creates a room & broadcasts a gift_event
  await bob.collection("rooms").doc("room_202").set(validRoomPayload(BOB_UID, true));
  await assertSucceeds(
    bob.collection("gift_events").doc("evt_1").set({
      roomId: "room_202",
      roomTitle: "Cricket & Chill",
      senderUid: BOB_UID,
      senderName: "Bob",
      senderAvatarUrl: "",
      recipientUid: ADMIN_UID,
      recipientName: "Chandra",
      giftId: "gift_1",
      giftName: "शाही ड्रैगन वीडियो",
      giftEmoji: "🐉",
      giftMediaUrl: "https://proj.supabase.co/storage/v1/object/public/swarroom-media/gifts/dragon.mp4",
      giftMediaType: "video",
      coinCost: 500,
      quantity: 1,
      isPublic: true,
      createdAt: serverTimestamp(),
    })
  );
  await assertSucceeds(verifiedAdmin.collection("gift_events").where("isPublic", "==", true).get());
  await assertFails(bob.collection("gift_events").doc("evt_1").delete());
  await assertSucceeds(verifiedAdmin.collection("gift_events").doc("evt_1").delete());
});

// 5. Level Configs & Level Reward Claims
test("Only verified admin can write level_configs; all signed-in users can read level_configs and claim own level rewards once", async () => {
  const verifiedAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();

  const levelPayload = {
    badgeLevel: 10,
    entryVideoUrl: "https://www.instagram.com/reel/Dfqs1NiPAe3/",
    avatarFrameUrl: "https://example.supabase.co/storage/v1/object/public/swarroom-media/frames/silver.gif",
    rewardCoins: 2500,
    profileBadgeUrl: "https://example.supabase.co/storage/v1/object/public/swarroom-media/badges/lv10.gif",
    updatedByUid: ADMIN_UID,
    updatedAt: serverTimestamp(),
  };

  await assertFails(bob.collection("level_configs").doc("10").set({ ...levelPayload, updatedByUid: BOB_UID }));
  await assertFails(verifiedAdmin.collection("level_configs").doc("99").set({ ...levelPayload, badgeLevel: 99 }));
  await assertSucceeds(verifiedAdmin.collection("level_configs").doc("10").set(levelPayload));
  await assertSucceeds(bob.collection("level_configs").get());

  // Level reward claim isolated per user & immutable
  const bobClaimId = `${BOB_UID}_10`;
  const aliceClaimId = `${ALICE_UID}_10`;
  await assertSucceeds(
    bob.collection("level_claims").doc(bobClaimId).set({
      userId: BOB_UID,
      badgeLevel: 10,
      coinsGranted: 2500,
      claimedAt: serverTimestamp(),
    })
  );
  await assertFails(
    bob.collection("level_claims").doc(aliceClaimId).set({
      userId: ALICE_UID,
      badgeLevel: 10,
      coinsGranted: 2500,
      claimedAt: serverTimestamp(),
    })
  );
  await assertFails(bob.collection("level_claims").doc(bobClaimId).update({ coinsGranted: 9999 }));
  await assertSucceeds(bob.collection("level_claims").where("userId", "==", BOB_UID).get());
  await assertFails(alice.collection("level_claims").get());
});

// 5b. CP 20-Level Configs (Entry video, Frame, Typing banner, Badge, Seat Heart Collision)
test("Only verified admin can write cp_level_configs (1..20); all signed-in users can read them", async () => {
  const verifiedAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const unauth = testEnv.unauthenticatedContext().firestore();

  const cpLevelPayload = {
    cpLevel: 14,
    entryVideoUrl: "https://example.supabase.co/storage/v1/object/public/swarroom-media/cp/entry14.mp4",
    avatarFrameUrl: "https://example.supabase.co/storage/v1/object/public/swarroom-media/cp/frame14.gif",
    typingBannerUrl: "https://example.supabase.co/storage/v1/object/public/swarroom-media/cp/typing14.gif",
    badgeUrl: "https://example.supabase.co/storage/v1/object/public/swarroom-media/cp/badge14.png",
    seatCollisionUrl: "https://example.supabase.co/storage/v1/object/public/swarroom-media/cp/heart_clash14.gif",
    collisionStyle: "flame_hearts",
    rewardCoins: 1500,
    updatedByUid: ADMIN_UID,
    updatedAt: serverTimestamp(),
  };

  await assertFails(unauth.collection("cp_level_configs").get());
  await assertFails(bob.collection("cp_level_configs").doc("14").set({ ...cpLevelPayload, updatedByUid: BOB_UID }));
  await assertFails(verifiedAdmin.collection("cp_level_configs").doc("21").set({ ...cpLevelPayload, cpLevel: 21 }));
  await assertFails(verifiedAdmin.collection("cp_level_configs").doc("14").set({ ...cpLevelPayload, cpLevel: 15 }));
  await assertSucceeds(verifiedAdmin.collection("cp_level_configs").doc("14").set(cpLevelPayload));
  await assertSucceeds(verifiedAdmin.collection("cp_level_configs").doc("20").set({ ...cpLevelPayload, cpLevel: 20, collisionStyle: "starlight_hearts" }));
  await assertSucceeds(bob.collection("cp_level_configs").get());
});

// 5c. SVIP 1..5 Frame & Badge ("ब्याज") Configs
test("Only verified admin can write svip_configs (1..5); all signed-in users can read them", async () => {
  const verifiedAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const unauth = testEnv.unauthenticatedContext().firestore();

  const svipPayload = {
    svipLevel: 3,
    avatarFrameUrl: "https://example.supabase.co/storage/v1/object/public/swarroom-media/svip_frames/tier3.gif",
    badgeUrl: "https://example.supabase.co/storage/v1/object/public/swarroom-media/svip_badges/tier3.png",
    updatedByUid: ADMIN_UID,
    updatedAt: serverTimestamp(),
  };

  await assertFails(unauth.collection("svip_configs").get());
  await assertFails(bob.collection("svip_configs").doc("3").set({ ...svipPayload, updatedByUid: BOB_UID }));
  await assertFails(verifiedAdmin.collection("svip_configs").doc("6").set({ ...svipPayload, svipLevel: 6 }));
  await assertFails(verifiedAdmin.collection("svip_configs").doc("3").set({ ...svipPayload, svipLevel: 2 }));
  await assertSucceeds(verifiedAdmin.collection("svip_configs").doc("3").set(svipPayload));
  await assertSucceeds(verifiedAdmin.collection("svip_configs").doc("5").set({ ...svipPayload, svipLevel: 5 }));
  await assertSucceeds(bob.collection("svip_configs").get());
});

// 6. Live Room Presence, Heartbeats & Entry Message Cleanup
test("Users manage own room presence heartbeat, host can prune stale presence, and users delete own join messages", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  const roomRef = alice.collection("rooms").doc("room_live_1");
  await assertSucceeds(roomRef.set(validRoomPayload(ALICE_UID, true)));
  await assertSucceeds(
    roomRef.collection("seats").doc("seat_1").set({
      roomId: "room_live_1",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      seatIndex: 1,
      occupantUid: BOB_UID,
      occupantName: "Bob",
      occupantAvatarUrl: "",
      isLocked: false,
      isMuted: false,
      isSpeaking: false,
      updatedAt: serverTimestamp(),
    })
  );

  const bobRoomRef = bob.collection("rooms").doc("room_live_1");

  // Seated user can refresh updatedAt heartbeat
  await assertSucceeds(
    bobRoomRef.collection("seats").doc("seat_1").update({
      updatedAt: serverTimestamp(),
    })
  );

  // Bob creates and updates own presence heartbeat
  const bobPresenceRef = bobRoomRef.collection("presence").doc(BOB_UID);
  await assertSucceeds(
    bobPresenceRef.set({
      userId: BOB_UID,
      roomId: "room_live_1",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      displayName: "Bob",
      avatarUrl: "",
      clubTag: "UP55",
      joinedAt: serverTimestamp(),
      lastSeenAt: serverTimestamp(),
    })
  );

  await assertFails(
    bobRoomRef.collection("presence").doc(ALICE_UID).set({
      userId: ALICE_UID,
      roomId: "room_live_1",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      displayName: "Spoof",
      avatarUrl: "",
      clubTag: "UP55",
      joinedAt: serverTimestamp(),
      lastSeenAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    bobPresenceRef.update({
      lastSeenAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    alice.collection("rooms").doc("room_live_1").collection("presence").where("isRoomPublic", "==", true).get()
  );

  // Room join message can be deleted by sender when leaving
  const msgRef = bobRoomRef.collection("messages").doc("sys_bob_join");
  await assertSucceeds(
    msgRef.set({
      roomId: "room_live_1",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      senderUid: BOB_UID,
      senderName: "Bob",
      senderAvatarUrl: "",
      text: "Bob का कमरे में स्वागत है",
      messageType: "join",
      badgeTag: "UP55",
      createdAt: serverTimestamp(),
    })
  );
  await assertSucceeds(msgRef.delete());

  // Room emoji reaction message with unique emojiId, emojiImageUrl, and emojiSymbol succeeds; invalid oversized URL fails
  const emojiMsgRef = bobRoomRef.collection("messages").doc("emo_bob_1");
  await assertSucceeds(
    emojiMsgRef.set({
      roomId: "room_live_1",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      senderUid: BOB_UID,
      senderName: "Bob",
      senderAvatarUrl: "",
      text: "लिंक इमोजी",
      messageType: "emoji",
      badgeTag: "UP55",
      emojiId: "emo_custom_2",
      emojiImageUrl: "https://cdn.example.com/emoji_2.gif",
      emojiSymbol: "",
      createdAt: serverTimestamp(),
    })
  );
  await assertFails(
    bobRoomRef.collection("messages").doc("emo_bob_too_long").set({
      roomId: "room_live_1",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      senderUid: BOB_UID,
      senderName: "Bob",
      senderAvatarUrl: "",
      text: "लिंक इमोजी",
      messageType: "emoji",
      badgeTag: "UP55",
      emojiId: "emo_custom_2",
      emojiImageUrl: "x".repeat(801),
      createdAt: serverTimestamp(),
    })
  );
  await assertSucceeds(emojiMsgRef.delete());

  // Room owner (Alice) can prune Bob's stale presence doc
  await assertSucceeds(roomRef.collection("presence").doc(BOB_UID).delete());
});

// 7. Global GitHub App Update Config
test("Only verified admin can configure app_config/update; signed-in users can read it", async () => {
  const verifiedAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const unauth = testEnv.unauthenticatedContext().firestore();

  const updatePayload = {
    githubRepoUrl: "https://github.com/chndra3735/SwarRoom",
    updatedByUid: ADMIN_UID,
    updatedAt: serverTimestamp(),
  };

  await assertFails(bob.collection("app_config").doc("update").set({ ...updatePayload, updatedByUid: BOB_UID }));
  await assertSucceeds(verifiedAdmin.collection("app_config").doc("update").set(updatePayload));
  await assertSucceeds(bob.collection("app_config").doc("update").get());
  await assertFails(bob.collection("app_config").get());
  await assertFails(unauth.collection("app_config").doc("update").get());
});

// 8. Private User Audit Profiles (Onboarding, Location, DOB, Conduct Checkbox, Admin Block) & 7-Month Activity Logs
test("Users save own onboarding audit profile & 7-month logs; ONLY verified admin can list/read all users and audit logs", async () => {
  const verifiedAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();

  const auditProfilePayload = {
    userId: ALICE_UID,
    numericId: "1234567890",
    userEmail: "alice@gmail.com",
    displayName: "Alice",
    avatarUrl: "https://lh3.googleusercontent.com/alice.jpg",
    dobIso: "2001-08-15",
    ageYears: 25,
    locationLabel: "Lucknow, Uttar Pradesh, India",
    locationLat: 26.85,
    locationLng: 80.95,
    locationStatus: "captured",
    termsAccepted: true,
    onboardingCompleted: true,
    isBlockedByAdmin: false,
    firstLoginAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };

  // Alice creates her own audit profile; cannot self-block or spoof Bob
  await assertSucceeds(alice.collection("user_audit_profiles").doc(ALICE_UID).set(auditProfilePayload));
  await assertFails(
    alice.collection("user_audit_profiles").doc(ALICE_UID).update({
      isBlockedByAdmin: true,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(bob.collection("user_audit_profiles").doc(ALICE_UID).get());
  await assertFails(bob.collection("user_audit_profiles").get());

  // Verified admin can list, inspect, and moderate block state
  await assertSucceeds(verifiedAdmin.collection("user_audit_profiles").get());
  await assertSucceeds(
    verifiedAdmin.collection("user_audit_profiles").doc(ALICE_UID).update({
      isBlockedByAdmin: true,
      updatedAt: serverTimestamp(),
    })
  );

  // 7-month retained activity log creation & duration update
  const sevenMonthsOut = new Date(Date.now() + 210 * 24 * 60 * 60 * 1000);
  const tooLongExpiry = new Date(Date.now() + 260 * 24 * 60 * 60 * 1000);
  const visitLogPayload = {
    userId: ALICE_UID,
    numericId: "1234567890",
    userEmail: "alice@gmail.com",
    userName: "Alice",
    userAvatarUrl: "https://lh3.googleusercontent.com/alice.jpg",
    activityType: "room_visit",
    roomId: "room_1",
    roomTitle: "Music Room",
    roomCode: "112233",
    conversationId: "",
    targetUid: "",
    targetNumericId: "",
    targetName: "",
    textContent: "",
    mediaUrl: "",
    dateKey: "2026-11-21",
    enteredAtMs: Date.now() - 60000,
    exitedAtMs: 0,
    durationSeconds: 0,
    createdAt: serverTimestamp(),
    expiresAt: sevenMonthsOut,
  };

  await assertSucceeds(alice.collection("user_activity_logs").doc("visit_1").set(visitLogPayload));
  await assertSucceeds(
    alice.collection("user_activity_logs").doc("visit_1").update({
      exitedAtMs: Date.now(),
      durationSeconds: 120,
    })
  );
  // Expiry > 225 days rejected
  await assertFails(
    alice.collection("user_activity_logs").doc("visit_bad_exp").set({
      ...visitLogPayload,
      expiresAt: tooLongExpiry,
    })
  );
  // Non-admin cannot read/list/delete activity logs; only admin can
  await assertFails(alice.collection("user_activity_logs").doc("visit_1").get());
  await assertFails(bob.collection("user_activity_logs").get());
  await assertFails(alice.collection("user_activity_logs").doc("visit_1").delete());
  await assertSucceeds(verifiedAdmin.collection("user_activity_logs").get());
  await assertSucceeds(verifiedAdmin.collection("user_activity_logs").doc("visit_1").delete());

  // Inbox DM image media write
  const convoId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    alice.collection("conversations").doc(convoId).set({
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantAvatars: { [ALICE_UID]: "", [BOB_UID]: "" },
      lastMessage: "DP भेजा",
      lastSenderUid: ALICE_UID,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    alice.collection("conversations").doc(convoId).collection("messages").doc("dm_img_1").set({
      conversationId: convoId,
      participantUids: [ALICE_UID, BOB_UID],
      senderUid: ALICE_UID,
      senderName: "Alice",
      text: "📷 फोटो / DP भेजा",
      mediaUrl: "https://proj.supabase.co/storage/v1/object/public/swarroom-media/dm/pic.jpg",
      mediaType: "image",
      createdAt: serverTimestamp(),
    })
  );
});

// 9. Room Settings Studio: Custom Theme, PIN Lock, Dynamic Seat Count, Managers (max 5), Kick Audit Logs & Numeric ID Lookup
test("Host configures theme/PIN/seats/managers; manager can lock/mute/kick non-owner and write kick_logs; numeric lookup forbids list", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieUid = "charlie_uid_3";
  const charlie = testEnv.authenticatedContext(charlieUid).firestore();

  // Numeric ID lookup allows get-by-ID for signed-in users, denies list and cross-user write
  await assertSucceeds(
    bob.collection("numeric_id_lookup").doc("2222222222").set({
      userId: BOB_UID,
      numericId: "2222222222",
      displayName: "Bob",
      avatarUrl: "",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(alice.collection("numeric_id_lookup").doc("2222222222").get());
  await assertFails(alice.collection("numeric_id_lookup").get());
  await assertFails(
    alice.collection("numeric_id_lookup").doc("3333333333").set({
      userId: BOB_UID,
      numericId: "3333333333",
      displayName: "Spoof",
      avatarUrl: "",
      updatedAt: serverTimestamp(),
    })
  );

  // Alice creates a room and seats
  const roomRef = alice.collection("rooms").doc("room_ctrl_1");
  await assertSucceeds(roomRef.set(validRoomPayload(ALICE_UID, true)));
  await assertSucceeds(
    roomRef.collection("seats").doc("seat_0").set({
      roomId: "room_ctrl_1",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      seatIndex: 0,
      occupantUid: ALICE_UID,
      occupantName: "Alice",
      occupantAvatarUrl: "",
      isLocked: false,
      isMuted: false,
      isSpeaking: false,
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    roomRef.collection("seats").doc("seat_1").set({
      roomId: "room_ctrl_1",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      seatIndex: 1,
      occupantUid: charlieUid,
      occupantName: "Charlie",
      occupantAvatarUrl: "",
      isLocked: false,
      isMuted: false,
      isSpeaking: false,
      updatedAt: serverTimestamp(),
    })
  );

  // Host updates custom background theme, PIN lock, seatCount, and assigns Bob as manager
  await assertSucceeds(
    roomRef.update({
      themeBackgroundUrl: "https://proj.supabase.co/storage/v1/object/public/swarroom-media/room_themes/royal.jpg",
      isPinLocked: true,
      roomPin: "4590",
      seatCount: 8,
      managerUids: [BOB_UID],
      updatedAt: serverTimestamp(),
    })
  );

  // Exceeding 5 managers fails
  await assertFails(
    roomRef.update({
      managerUids: ["m1", "m2", "m3", "m4", "m5", "m6"],
      updatedAt: serverTimestamp(),
    })
  );

  // Non-owner Bob cannot resize seatCount
  await assertFails(
    bob.collection("rooms").doc("room_ctrl_1").update({
      seatCount: 12,
      updatedAt: serverTimestamp(),
    })
  );

  // Manager Bob can mute & kick Charlie (non-owner) and record a kick_log
  const bobRoom = bob.collection("rooms").doc("room_ctrl_1");
  await assertSucceeds(
    bobRoom.collection("seats").doc("seat_1").update({
      isMuted: true,
      isSpeaking: false,
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    bobRoom.collection("seats").doc("seat_1").update({
      occupantUid: "",
      occupantName: "",
      occupantAvatarUrl: "",
      isMuted: false,
      isSpeaking: false,
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    bobRoom.collection("kick_logs").doc("kick_1").set({
      roomId: "room_ctrl_1",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      actorUid: BOB_UID,
      actorNumericId: "2222222222",
      actorName: "Bob",
      actorAvatarUrl: "",
      actorRole: "manager",
      targetUid: charlieUid,
      targetNumericId: "3333333333",
      targetName: "Charlie",
      targetAvatarUrl: "",
      reason: "रूम नियम उल्लंघन",
      kickedAtMs: Date.now(),
      createdAt: serverTimestamp(),
    })
  );

  // Manager Bob CANNOT mute or kick Host Alice, and Charlie cannot forge a kick_log
  await assertFails(
    bobRoom.collection("seats").doc("seat_0").update({
      isMuted: true,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    charlie.collection("rooms").doc("room_ctrl_1").collection("kick_logs").doc("kick_fake").set({
      roomId: "room_ctrl_1",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      actorUid: charlieUid,
      actorNumericId: "3333333333",
      actorName: "Charlie",
      actorAvatarUrl: "",
      actorRole: "manager",
      targetUid: "other_uid",
      targetNumericId: "4444444444",
      targetName: "Other",
      targetAvatarUrl: "",
      reason: "",
      kickedAtMs: Date.now(),
      createdAt: serverTimestamp(),
    })
  );

  // Room owner & members can list kick_logs; manager/kicked user cannot delete, ONLY room owner can remove from kick list
  await assertSucceeds(roomRef.collection("kick_logs").where("isRoomPublic", "==", true).get());
  await assertFails(bobRoom.collection("kick_logs").doc("kick_1").delete());
  await assertFails(charlie.collection("rooms").doc("room_ctrl_1").collection("kick_logs").doc("kick_1").delete());
  await assertSucceeds(roomRef.collection("kick_logs").doc("kick_1").delete());
});

// 10. CP / Best-Friend Pair Linking, Agreement Notification, Gift Level XP & Public Joint Visibility
test("CP linking requires partner acceptance, keeps pending private, allows accepted visibility & gift XP increment", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext("charlie_uid_3").firestore();
  const unauth = testEnv.unauthenticatedContext().firestore();

  const sorted = [ALICE_UID, BOB_UID].sort();
  const pairId = `cp_${sorted[0]}_${sorted[1]}`;
  const pendingPayload = {
    memberUids: sorted,
    memberNumericIds: { [ALICE_UID]: "1111111111", [BOB_UID]: "2222222222" },
    memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
    memberAvatars: { [ALICE_UID]: "", [BOB_UID]: "" },
    requesterUid: ALICE_UID,
    recipientUid: BOB_UID,
    status: "pending",
    cpXp: 0,
    totalGiftsCount: 0,
    bondTitle: "कपल / जोड़ी 💖",
    acceptedAtMs: 0,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };

  // Unauthenticated or spoofed pair creation must fail
  await assertFails(unauth.collection("cp_links").doc(pairId).set(pendingPayload));
  await assertFails(charlie.collection("cp_links").doc(pairId).set(pendingPayload));
  await assertFails(alice.collection("cp_links").doc(pairId).set({ ...pendingPayload, status: "accepted", acceptedAtMs: Date.now() }));

  // Alice creates valid pending CP request
  await assertSucceeds(alice.collection("cp_links").doc(pairId).set(pendingPayload));

  // Pending request is visible to Bob & Alice via array-contains, hidden from Charlie
  await assertSucceeds(bob.collection("cp_links").where("memberUids", "array-contains", BOB_UID).get());
  await assertFails(charlie.collection("cp_links").doc(pairId).get());

  // Alice (requester) cannot self-accept; Bob (recipient) accepts
  await assertFails(
    alice.collection("cp_links").doc(pairId).update({
      status: "accepted",
      acceptedAtMs: Date.now(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    bob.collection("cp_links").doc(pairId).update({
      status: "accepted",
      acceptedAtMs: Date.now(),
      updatedAt: serverTimestamp(),
    })
  );

  // Once accepted, any signed-in room member (Charlie) can read & list accepted bonds
  await assertSucceeds(charlie.collection("cp_links").where("status", "==", "accepted").get());
  await assertSucceeds(charlie.collection("cp_links").doc(pairId).get());

  // Either partner can increment gift XP & count; outsider Charlie cannot; negative decrement fails
  await assertSucceeds(
    alice.collection("cp_links").doc(pairId).update({
      cpXp: 500,
      totalGiftsCount: 2,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    bob.collection("cp_links").doc(pairId).update({
      cpXp: 100,
      totalGiftsCount: 1,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    charlie.collection("cp_links").doc(pairId).update({
      cpXp: 999,
      totalGiftsCount: 5,
      updatedAt: serverTimestamp(),
    })
  );

  // Outsider cannot break up pair; either partner can delete
  await assertFails(charlie.collection("cp_links").doc(pairId).delete());
  await assertSucceeds(bob.collection("cp_links").doc(pairId).delete());
});

// 11. Admin Coin Grant by 10-Digit ID on Target User Profiles
test("Verified admin can add coins to any user profile; non-admin, spoofed admin, decrement, or field tampering fail", async () => {
  const verifiedAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const spoofedAdmin = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));

  // Non-admin and unverified email cannot modify Alice's coins
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      coins: 50000,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    spoofedAdmin.collection("users").doc(ALICE_UID).update({
      coins: 50000,
      updatedAt: serverTimestamp(),
    })
  );

  // Admin cannot tamper with displayName or decrease coins
  await assertFails(
    verifiedAdmin.collection("users").doc(ALICE_UID).update({
      displayName: "ChangedByAdmin",
      coins: 50000,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    verifiedAdmin.collection("users").doc(ALICE_UID).update({
      coins: 100,
      updatedAt: serverTimestamp(),
    })
  );

  // Verified admin succeeds adding large coin amounts (coins + updatedAt only)
  await assertSucceeds(
    verifiedAdmin.collection("users").doc(ALICE_UID).update({
      coins: 5000000500,
      updatedAt: serverTimestamp(),
    })
  );
});

// 12. Room 5-Tier Rocket Charge & Top-3 Launch Payout Claims + User HP Updates
test("Room rocket charge requires valid room & tier (1..5), allows Top-3 claim once, and updates winner HP & coins", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieUid = "charlie_uid_3";
  const daveUid = "dave_uid_4";
  const charlie = testEnv.authenticatedContext(charlieUid).firestore();
  const dave = testEnv.authenticatedContext(daveUid).firestore();

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(bob.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID)));
  await assertSucceeds(alice.collection("rooms").doc("room_rkt_1").set(validRoomPayload(ALICE_UID, true)));

  // Reject rocket state for missing room or invalid level 6
  await assertFails(
    alice.collection("room_rockets").doc("missing_room").set({
      roomId: "missing_room",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      rocketLevel: 1,
      currentCoins: 50000,
      targetCoins: 1063040,
      contributors: { [ALICE_UID]: 50000 },
      contributorNames: { [ALICE_UID]: "Alice" },
      contributorAvatars: { [ALICE_UID]: "" },
      lastLaunchId: "",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    alice.collection("room_rockets").doc("room_rkt_1").set({
      roomId: "room_rkt_1",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      rocketLevel: 6,
      currentCoins: 50000,
      targetCoins: 1063040,
      contributors: { [ALICE_UID]: 50000 },
      contributorNames: { [ALICE_UID]: "Alice" },
      contributorAvatars: { [ALICE_UID]: "" },
      lastLaunchId: "",
      updatedAt: serverTimestamp(),
    })
  );

  // Valid room rocket creation and charge update
  const rocketRef = alice.collection("room_rockets").doc("room_rkt_1");
  await assertSucceeds(
    rocketRef.set({
      roomId: "room_rkt_1",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      rocketLevel: 1,
      currentCoins: 500000,
      targetCoins: 1063040,
      contributors: { [ALICE_UID]: 500000 },
      contributorNames: { [ALICE_UID]: "Alice" },
      contributorAvatars: { [ALICE_UID]: "" },
      lastLaunchId: "",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    bob.collection("room_rockets").doc("room_rkt_1").update({
      isRoomPublic: true,
      rocketLevel: 2,
      currentCoins: 0,
      targetCoins: 1900040,
      contributors: {},
      contributorNames: {},
      contributorAvatars: {},
      lastLaunchId: "launch_1",
      cycleStartAtMs: 1797400800000,
      updatedAt: serverTimestamp(),
    })
  );

  // Reject negative cycleStartAtMs, allow 6:00 AM daily reset back to LV.1 from 0 coins
  await assertFails(
    bob.collection("room_rockets").doc("room_rkt_1").update({
      cycleStartAtMs: -5,
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    bob.collection("room_rockets").doc("room_rkt_1").update({
      isRoomPublic: true,
      rocketLevel: 1,
      currentCoins: 0,
      targetCoins: 1063040,
      contributors: {},
      contributorNames: {},
      contributorAvatars: {},
      lastLaunchId: "launch_1",
      cycleStartAtMs: 1797487200000,
      updatedAt: serverTimestamp(),
    })
  );

  // Launch event created by Bob (with Top 3 = Alice, Bob, Charlie; Dave ranked 4th is NOT in winnerUids)
  const launchPayload = {
    roomId: "room_rkt_1",
    roomTitle: "Swar Lounge",
    launcherUid: BOB_UID,
    rocketLevel: 1,
    targetCoins: 1063040,
    totalRewardCoins: 28000,
    totalRewardHp: 2000,
    winnerUids: [ALICE_UID, BOB_UID, charlieUid],
    winnerNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob", [charlieUid]: "Charlie" },
    winnerAvatars: { [ALICE_UID]: "", [BOB_UID]: "", [charlieUid]: "" },
    winnerContributions: { [ALICE_UID]: 600000, [BOB_UID]: 300000, [charlieUid]: 163040 },
    winnerRewardCoins: { [ALICE_UID]: 9334, [BOB_UID]: 9333, [charlieUid]: 9333 },
    winnerRewardHp: { [ALICE_UID]: 668, [BOB_UID]: 666, [charlieUid]: 666 },
    claimedUids: [BOB_UID],
    createdAt: serverTimestamp(),
  };

  await assertSucceeds(bob.collection("rocket_launches").doc("launch_1").set(launchPayload));

  // Query matches repository observeRoomRocketLaunches
  await assertSucceeds(alice.collection("rocket_launches").where("roomId", "==", "room_rkt_1").get());

  // Non-winner Dave (#4) CANNOT claim launch_1
  await assertFails(
    dave.collection("rocket_launches").doc("launch_1").update({
      claimedUids: [BOB_UID, daveUid],
    })
  );

  // Winner Bob CANNOT double-claim
  await assertFails(
    bob.collection("rocket_launches").doc("launch_1").update({
      claimedUids: [BOB_UID, BOB_UID],
    })
  );

  // Winner Alice CANNOT tamper with winnerRewardCoins while claiming
  await assertFails(
    alice.collection("rocket_launches").doc("launch_1").update({
      claimedUids: [BOB_UID, ALICE_UID],
      winnerRewardCoins: { [ALICE_UID]: 999999, [BOB_UID]: 0, [charlieUid]: 0 },
    })
  );

  // Winner Alice claims once cleanly and updates her HP + coins
  await assertSucceeds(
    alice.collection("rocket_launches").doc("launch_1").update({
      claimedUids: [BOB_UID, ALICE_UID],
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      coins: 10834,
      hp: 2168,
      updatedAt: serverTimestamp(),
    })
  );

  // Winner Charlie claims once too
  await assertSucceeds(
    charlie.collection("rocket_launches").doc("launch_1").update({
      claimedUids: [BOB_UID, ALICE_UID, charlieUid],
    })
  );
});

// 11. Equipped level cosmetics (choose unlocked tier or plain 0, reject invalid) & Admin Level/HP +/-
test("Users can equip or clear unlocked cosmetic tiers and verified admin can adjust user HP up or down", async () => {
  const verifiedAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));

  // Alice equips LV.20 frame, LV.10 typing box, and sets entry video to plain/off (0)
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      equippedFrameLevel: 20,
      equippedTypingLevel: 10,
      equippedEntryVideoLevel: 0,
      updatedAt: serverTimestamp(),
    })
  );

  // Invalid out-of-range cosmetic level must fail
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      equippedFrameLevel: 150,
      updatedAt: serverTimestamp(),
    })
  );

  // Non-admin Bob cannot change Alice's HP
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      hp: 4778163,
      updatedAt: serverTimestamp(),
    })
  );

  // Verified admin can increase Alice's HP (e.g. LV.120) AND decrease it later (e.g. LV.10)
  await assertSucceeds(
    verifiedAdmin.collection("users").doc(ALICE_UID).update({
      hp: 4778163,
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    verifiedAdmin.collection("users").doc(ALICE_UID).update({
      hp: 31149,
      updatedAt: serverTimestamp(),
    })
  );

  // Verified admin still cannot reduce coins
  await assertFails(
    verifiedAdmin.collection("users").doc(ALICE_UID).update({
      coins: 10,
      updatedAt: serverTimestamp(),
    })
  );
});

// 13. Admin Rocket Frame Links (rocket_tier_configs/1..5), Launch Delivery, and Winner Frame Wearing
test("Verified admin manages rocket_tier_configs (1..5), launches deliver rewardFrameUrl, and Top-3 winners equip won frames", async () => {
  const verifiedAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(bob.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID)));
  await assertSucceeds(alice.collection("rooms").doc("room_rkt_frame").set(validRoomPayload(ALICE_UID, true)));

  const frameUrl = "https://cdn.example.com/rocket_lv2_frame.png";

  // Non-admin Bob cannot configure rocket tier frame
  await assertFails(
    bob.collection("rocket_tier_configs").doc("2").set({
      rocketLevel: 2,
      avatarFrameUrl: frameUrl,
      updatedByUid: BOB_UID,
      updatedAt: serverTimestamp(),
    })
  );

  // Invalid tier ID 6 must fail even for admin
  await assertFails(
    verifiedAdmin.collection("rocket_tier_configs").doc("6").set({
      rocketLevel: 6,
      avatarFrameUrl: frameUrl,
      updatedByUid: ADMIN_UID,
      updatedAt: serverTimestamp(),
    })
  );

  // Verified admin saves rocket LV.2 frame link
  await assertSucceeds(
    verifiedAdmin.collection("rocket_tier_configs").doc("2").set({
      rocketLevel: 2,
      avatarFrameUrl: frameUrl,
      updatedByUid: ADMIN_UID,
      updatedAt: serverTimestamp(),
    })
  );

  // Signed-in users can read rocket_tier_configs
  await assertSucceeds(alice.collection("rocket_tier_configs").get());

  // Launch carries rewardFrameUrl
  await assertSucceeds(
    bob.collection("rocket_launches").doc("launch_frame_2").set({
      roomId: "room_rkt_frame",
      roomTitle: "Rocket Frame Lounge",
      launcherUid: BOB_UID,
      rocketLevel: 2,
      targetCoins: 1900040,
      totalRewardCoins: 52500,
      totalRewardHp: 6000,
      winnerUids: [BOB_UID, ALICE_UID],
      winnerNames: { [BOB_UID]: "Bob", [ALICE_UID]: "Alice" },
      winnerAvatars: { [BOB_UID]: "", [ALICE_UID]: "" },
      winnerContributions: { [BOB_UID]: 1200000, [ALICE_UID]: 700040 },
      winnerRewardCoins: { [BOB_UID]: 26250, [ALICE_UID]: 26250 },
      winnerRewardHp: { [BOB_UID]: 3000, [ALICE_UID]: 3000 },
      claimedUids: [BOB_UID],
      rewardFrameUrl: frameUrl,
      createdAt: serverTimestamp(),
    })
  );

  // Top-3 winner Alice claims and equips won rocket frame onto her UserProfile
  await assertSucceeds(
    alice.collection("rocket_launches").doc("launch_frame_2").update({
      claimedUids: [BOB_UID, ALICE_UID],
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      coins: 27750,
      hp: 3000,
      awardedRocketFrames: { "2": frameUrl },
      equippedRocketFrameLevel: 2,
      updatedAt: serverTimestamp(),
    })
  );

  // Out-of-bounds equippedRocketFrameLevel (6) fails
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      equippedRocketFrameLevel: 6,
      updatedAt: serverTimestamp(),
    })
  );
});

// 14. Admin Fresh-Start Reset Permissions (wipe test users, rooms, chats, logs while preserving non-admin isolation)
test("Verified admin can list & wipe test user/room/chat/activity collections while non-admin & unverified admin remain blocked", async () => {
  const verifiedAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const unverifiedAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();

  // Seed test user data & catalog data
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(
    alice.collection("numeric_id_lookup").doc("1234567890").set({
      userId: ALICE_UID,
      numericId: "1234567890",
      displayName: "Alice",
      avatarUrl: "",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    alice.collection("user_audit_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      numericId: "1234567890",
      userEmail: "alice@gmail.com",
      displayName: "Alice",
      avatarUrl: "",
      dobIso: "2001-08-15",
      ageYears: 25,
      locationLabel: "Lucknow",
      locationLat: 26.85,
      locationLng: 80.95,
      locationStatus: "captured",
      termsAccepted: true,
      onboardingCompleted: true,
      isBlockedByAdmin: false,
      firstLoginAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    alice.collection("level_claims").doc(`${ALICE_UID}_1`).set({
      userId: ALICE_UID,
      badgeLevel: 1,
      coinsGranted: 500,
      claimedAt: serverTimestamp(),
    })
  );

  // Seed private room with seat, message, presence, kick_log, rocket
  const roomRef = alice.collection("rooms").doc("room_priv_reset");
  await assertSucceeds(roomRef.set(validRoomPayload(ALICE_UID, false)));
  await assertSucceeds(
    roomRef.collection("seats").doc("seat_0").set({
      roomId: "room_priv_reset",
      roomOwnerId: ALICE_UID,
      isRoomPublic: false,
      seatIndex: 0,
      occupantUid: ALICE_UID,
      occupantName: "Alice",
      occupantAvatarUrl: "",
      isLocked: false,
      isMuted: false,
      isSpeaking: false,
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    roomRef.collection("messages").doc("msg_1").set({
      roomId: "room_priv_reset",
      roomOwnerId: ALICE_UID,
      isRoomPublic: false,
      senderUid: ALICE_UID,
      senderName: "Alice",
      senderAvatarUrl: "",
      text: "Hello test",
      messageType: "text",
      badgeTag: "",
      createdAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    roomRef.collection("presence").doc(ALICE_UID).set({
      userId: ALICE_UID,
      roomId: "room_priv_reset",
      roomOwnerId: ALICE_UID,
      isRoomPublic: false,
      displayName: "Alice",
      avatarUrl: "",
      clubTag: "UP55",
      joinedAt: serverTimestamp(),
      lastSeenAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    roomRef.collection("kick_logs").doc("kick_1").set({
      roomId: "room_priv_reset",
      roomOwnerId: ALICE_UID,
      isRoomPublic: false,
      actorUid: ALICE_UID,
      actorNumericId: "1234567890",
      actorName: "Alice",
      actorAvatarUrl: "",
      actorRole: "owner",
      targetUid: BOB_UID,
      targetNumericId: "2222222222",
      targetName: "Bob",
      targetAvatarUrl: "",
      reason: "Test",
      kickedAtMs: Date.now(),
      createdAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    alice.collection("room_rockets").doc("room_priv_reset").set({
      roomId: "room_priv_reset",
      roomOwnerId: ALICE_UID,
      isRoomPublic: false,
      rocketLevel: 1,
      currentCoins: 1000,
      targetCoins: 1063040,
      contributors: { [ALICE_UID]: 1000 },
      contributorNames: { [ALICE_UID]: "Alice" },
      contributorAvatars: { [ALICE_UID]: "" },
      lastLaunchId: "",
      updatedAt: serverTimestamp(),
    })
  );

  // Seed private moment, private gift event, and CP link
  await assertSucceeds(
    alice.collection("moments").doc("moment_priv_1").set({
      authorUid: ALICE_UID,
      authorName: "Alice",
      authorAvatarUrl: "",
      caption: "Test moment",
      mediaUrl: "https://example.supabase.co/storage/v1/object/public/swarroom-media/moments/1.jpg",
      mediaType: "image",
      isPublic: false,
      likesCount: 0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  const cpPairId = `cp_${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    alice.collection("cp_links").doc(cpPairId).set({
      memberUids: [ALICE_UID, BOB_UID],
      memberNumericIds: { [ALICE_UID]: "1234567890", [BOB_UID]: "2222222222" },
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberAvatars: { [ALICE_UID]: "", [BOB_UID]: "" },
      requesterUid: ALICE_UID,
      recipientUid: BOB_UID,
      status: "pending",
      cpXp: 0,
      totalGiftsCount: 0,
      bondTitle: "कपल / जोड़ी 💖",
      acceptedAtMs: 0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Seed conversation + DM
  const convoId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    alice.collection("conversations").doc(convoId).set({
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantAvatars: { [ALICE_UID]: "", [BOB_UID]: "" },
      lastMessage: "Hi",
      lastSenderUid: ALICE_UID,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    alice.collection("conversations").doc(convoId).collection("messages").doc("dm_1").set({
      conversationId: convoId,
      participantUids: [ALICE_UID, BOB_UID],
      senderUid: ALICE_UID,
      senderName: "Alice",
      text: "Test DM",
      createdAt: serverTimestamp(),
    })
  );

  // Non-admin Bob & unverified admin MUST FAIL to list or wipe Alice's data
  await assertFails(bob.collection("users").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).delete());
  await assertFails(bob.collection("numeric_id_lookup").get());
  await assertFails(bob.collection("numeric_id_lookup").doc("1234567890").delete());
  await assertFails(bob.collection("level_claims").doc(`${ALICE_UID}_1`).delete());
  await assertFails(bob.collection("conversations").doc(convoId).delete());
  await assertFails(bob.collection("rooms").doc("room_priv_reset").delete());
  await assertFails(unverifiedAdmin.collection("users").doc(ALICE_UID).delete());
  await assertFails(unverifiedAdmin.collection("rooms").doc("room_priv_reset").delete());

  // Verified admin CAN list and delete room subcollections + rooms + conversations + user records
  await assertSucceeds(verifiedAdmin.collection("users").get());
  await assertSucceeds(verifiedAdmin.collection("rooms").get());
  await assertSucceeds(verifiedAdmin.collection("numeric_id_lookup").get());
  await assertSucceeds(verifiedAdmin.collection("conversations").get());
  await assertSucceeds(verifiedAdmin.collection("moments").get());
  await assertSucceeds(verifiedAdmin.collection("cp_links").get());
  await assertSucceeds(verifiedAdmin.collection("level_claims").get());

  const adminRoomRef = verifiedAdmin.collection("rooms").doc("room_priv_reset");
  await assertSucceeds(adminRoomRef.collection("seats").doc("seat_0").delete());
  await assertSucceeds(adminRoomRef.collection("messages").doc("msg_1").delete());
  await assertSucceeds(adminRoomRef.collection("presence").doc(ALICE_UID).delete());
  await assertSucceeds(adminRoomRef.collection("kick_logs").doc("kick_1").delete());
  await assertSucceeds(adminRoomRef.delete());

  await assertSucceeds(verifiedAdmin.collection("room_rockets").doc("room_priv_reset").delete());
  await assertSucceeds(verifiedAdmin.collection("moments").doc("moment_priv_1").delete());
  await assertSucceeds(verifiedAdmin.collection("cp_links").doc(cpPairId).delete());
  await assertSucceeds(verifiedAdmin.collection("conversations").doc(convoId).collection("messages").doc("dm_1").delete());
  await assertSucceeds(verifiedAdmin.collection("conversations").doc(convoId).delete());
  await assertSucceeds(verifiedAdmin.collection("level_claims").doc(`${ALICE_UID}_1`).delete());
  await assertSucceeds(verifiedAdmin.collection("numeric_id_lookup").doc("1234567890").delete());
  await assertSucceeds(verifiedAdmin.collection("user_audit_profiles").doc(ALICE_UID).delete());
  await assertSucceeds(verifiedAdmin.collection("users").doc(ALICE_UID).delete());
});

// 15. Canonical 1-Gmail = 1-Account Lock & Verified UID Consolidation
test("Canonical email_accounts enforces 1 Gmail = 1 ID lock, prevents spoofing/block bypass, and allows verified UID migration", async () => {
  const verifiedAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceUid1 = "alice_login_uid_1";
  const aliceUid2 = "alice_login_uid_2";
  const alice1 = testEnv.authenticatedContext(aliceUid1, {
    email: "Alice@gmail.com",
    email_verified: true,
  }).firestore();
  const alice2 = testEnv.authenticatedContext(aliceUid2, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceSpoof = testEnv.authenticatedContext("alice_spoof_uid", {
    email: "alice@gmail.com",
    email_verified: false,
  }).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();

  const emailDoc = "alice@gmail.com";
  const canonicalId = "4455667788";

  // Unverified spoof or Bob CANNOT create or read alice@gmail.com email_accounts lock
  await assertFails(
    aliceSpoof.collection("email_accounts").doc(emailDoc).set({
      normalizedEmail: emailDoc,
      primaryUid: "alice_spoof_uid",
      activeUid: "alice_spoof_uid",
      knownUids: ["alice_spoof_uid"],
      numericId: canonicalId,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(bob.collection("email_accounts").doc(emailDoc).get());
  await assertFails(bob.collection("email_accounts").get());

  // Verified Alice #1 creates her canonical lock + user + audit profile
  await assertSucceeds(
    alice1.collection("email_accounts").doc(emailDoc).set({
      normalizedEmail: emailDoc,
      primaryUid: aliceUid1,
      activeUid: aliceUid1,
      knownUids: [aliceUid1],
      numericId: canonicalId,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(alice1.collection("users").doc(aliceUid1).set(validUserPayload(aliceUid1)));
  await assertSucceeds(
    alice1.collection("user_audit_profiles").doc(aliceUid1).set({
      userId: aliceUid1,
      numericId: canonicalId,
      userEmail: emailDoc,
      displayName: "Alice",
      avatarUrl: "",
      dobIso: "1996-01-01",
      ageYears: 30,
      locationLabel: "Lucknow, UP, India",
      locationLat: 26.85,
      locationLng: 80.95,
      locationStatus: "captured",
      termsAccepted: true,
      onboardingCompleted: true,
      isBlockedByAdmin: false,
      firstLoginAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Admin blocks Alice #1
  await assertSucceeds(
    verifiedAdmin.collection("user_audit_profiles").doc(aliceUid1).update({
      isBlockedByAdmin: true,
      updatedAt: serverTimestamp(),
    })
  );

  // If Alice signs in again with verified same Gmail under aliceUid2:
  // Bob still cannot read Alice's audit profile or delete Alice #1's docs
  await assertFails(bob.collection("user_audit_profiles").doc(aliceUid1).get());
  await assertFails(bob.collection("users").doc(aliceUid1).delete());

  // Alice #2 CANNOT bypass isBlockedByAdmin: true by creating isBlockedByAdmin: false
  await assertFails(
    alice2.collection("user_audit_profiles").doc(aliceUid2).set({
      userId: aliceUid2,
      numericId: canonicalId,
      userEmail: emailDoc,
      displayName: "Alice",
      avatarUrl: "",
      dobIso: "1996-01-01",
      ageYears: 30,
      locationLabel: "Lucknow, UP, India",
      locationLat: 26.85,
      locationLng: 80.95,
      locationStatus: "captured",
      termsAccepted: true,
      onboardingCompleted: true,
      isBlockedByAdmin: false,
      firstLoginAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Alice #2 CAN read her own previous audit doc & migrate WITH isBlockedByAdmin preserved, then update email lock & delete stale doc
  await assertSucceeds(alice2.collection("user_audit_profiles").doc(aliceUid1).get());
  await assertSucceeds(alice2.collection("users").doc(aliceUid2).set(validUserPayload(aliceUid2)));
  await assertSucceeds(
    alice2.collection("user_audit_profiles").doc(aliceUid2).set({
      userId: aliceUid2,
      numericId: canonicalId,
      userEmail: emailDoc,
      displayName: "Alice",
      avatarUrl: "",
      dobIso: "1996-01-01",
      ageYears: 30,
      locationLabel: "Lucknow, UP, India",
      locationLat: 26.85,
      locationLng: 80.95,
      locationStatus: "captured",
      termsAccepted: true,
      onboardingCompleted: true,
      isBlockedByAdmin: true,
      firstLoginAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    alice2.collection("email_accounts").doc(emailDoc).update({
      activeUid: aliceUid2,
      knownUids: [aliceUid1, aliceUid2],
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(alice2.collection("user_audit_profiles").doc(aliceUid1).delete());
  await assertSucceeds(alice2.collection("users").doc(aliceUid1).delete());

  // Cannot hijack numericId or drop knownUids history
  await assertFails(
    alice2.collection("email_accounts").doc(emailDoc).update({
      numericId: "9999999999",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    alice2.collection("email_accounts").doc(emailDoc).update({
      knownUids: [aliceUid2],
      updatedAt: serverTimestamp(),
    })
  );

  // Admin can list and clean up email_accounts
  await assertSucceeds(verifiedAdmin.collection("email_accounts").get());
  await assertSucceeds(verifiedAdmin.collection("email_accounts").doc(emailDoc).delete());
});

// 15. Cross-Room & Inbox DM User Blocking + Owner/Self Unblock Rules
test("Blocking a user blocks their entry/seats/chat in blocker's rooms and blocks DM chat box until unblocked", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieUid = "charlie_uid_3";
  const charlie = testEnv.authenticatedContext(charlieUid).firestore();

  // Setup Alice's room + open seat + existing conversation between Alice and Bob
  const aliceRoomRef = alice.collection("rooms").doc("room_block_1");
  await assertSucceeds(aliceRoomRef.set(validRoomPayload(ALICE_UID, true)));
  await assertSucceeds(
    aliceRoomRef.collection("seats").doc("seat_0").set({
      roomId: "room_block_1",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      seatIndex: 0,
      occupantUid: "",
      occupantName: "",
      occupantAvatarUrl: "",
      isLocked: false,
      isMuted: false,
      isSpeaking: false,
      updatedAt: serverTimestamp(),
    })
  );

  const convoId = [ALICE_UID, BOB_UID].sort().join("_");
  await assertSucceeds(
    alice.collection("conversations").doc(convoId).set({
      participantUids: [ALICE_UID, BOB_UID].sort(),
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantAvatars: { [ALICE_UID]: "", [BOB_UID]: "" },
      lastMessage: "Hi Bob",
      lastSenderUid: ALICE_UID,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  const blockDocId = `${ALICE_UID}_${BOB_UID}`;
  const validBlockPayload = {
    blockerUid: ALICE_UID,
    blockedUid: BOB_UID,
    blockedName: "Bob",
    blockedNumericId: "2222222222",
    blockedAvatarUrl: "",
    createdAt: serverTimestamp(),
  };

  // Spoofed block or wrong doc ID fails
  await assertFails(bob.collection("user_blocks").doc(blockDocId).set(validBlockPayload));
  await assertFails(alice.collection("user_blocks").doc("wrong_doc_id").set(validBlockPayload));

  // Alice blocks Bob
  await assertSucceeds(alice.collection("user_blocks").doc(blockDocId).set(validBlockPayload));

  // Both Alice and Bob can inspect the block doc; Charlie cannot
  await assertSucceeds(alice.collection("user_blocks").doc(blockDocId).get());
  await assertSucceeds(bob.collection("user_blocks").doc(blockDocId).get());
  await assertFails(charlie.collection("user_blocks").doc(blockDocId).get());

  // Blocked Bob CANNOT join presence, send room message, or take seat in Alice's room
  const bobRoom = bob.collection("rooms").doc("room_block_1");
  await assertFails(
    bobRoom.collection("presence").doc(BOB_UID).set({
      userId: BOB_UID,
      roomId: "room_block_1",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      displayName: "Bob",
      avatarUrl: "",
      clubTag: "UP55",
      joinedAt: serverTimestamp(),
      lastSeenAt: serverTimestamp(),
    })
  );
  await assertFails(
    bobRoom.collection("messages").doc("msg_blocked").set({
      roomId: "room_block_1",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      senderUid: BOB_UID,
      senderName: "Bob",
      senderAvatarUrl: "",
      text: "Hello",
      messageType: "text",
      badgeTag: "LV1",
      createdAt: serverTimestamp(),
    })
  );
  await assertFails(
    bobRoom.collection("seats").doc("seat_0").update({
      occupantUid: BOB_UID,
      occupantName: "Bob",
      occupantAvatarUrl: "",
      isMuted: false,
      isSpeaking: false,
      updatedAt: serverTimestamp(),
    })
  );

  // Blocked pair CANNOT send DM messages in Inbox chat box
  await assertFails(
    bob.collection("conversations").doc(convoId).collection("messages").doc("dm_blocked_bob").set({
      conversationId: convoId,
      participantUids: [ALICE_UID, BOB_UID].sort(),
      senderUid: BOB_UID,
      senderName: "Bob",
      text: "Blocked DM",
      createdAt: serverTimestamp(),
    })
  );
  await assertFails(
    alice.collection("conversations").doc(convoId).collection("messages").doc("dm_blocked_alice").set({
      conversationId: convoId,
      participantUids: [ALICE_UID, BOB_UID].sort(),
      senderUid: ALICE_UID,
      senderName: "Alice",
      text: "Blocked DM from blocker",
      createdAt: serverTimestamp(),
    })
  );

  // Bob CANNOT unblock himself; Alice CAN unblock Bob
  await assertFails(bob.collection("user_blocks").doc(blockDocId).delete());
  await assertSucceeds(alice.collection("user_blocks").doc(blockDocId).delete());

  // After unblock, Bob CAN enter Alice's room and send DMs again
  await assertSucceeds(
    bobRoom.collection("presence").doc(BOB_UID).set({
      userId: BOB_UID,
      roomId: "room_block_1",
      roomOwnerId: ALICE_UID,
      isRoomPublic: true,
      displayName: "Bob",
      avatarUrl: "",
      clubTag: "UP55",
      joinedAt: serverTimestamp(),
      lastSeenAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    bob.collection("conversations").doc(convoId).collection("messages").doc("dm_after_unblock").set({
      conversationId: convoId,
      participantUids: [ALICE_UID, BOB_UID].sort(),
      senderUid: BOB_UID,
      senderName: "Bob",
      text: "Unblocked DM!",
      createdAt: serverTimestamp(),
    })
  );
});

// 21. SVIP 1-5 INR Recharge, Gold Coin Reward Claim & Cycle Demotion Rules
test("Only verified admin can credit SVIP recharges; user can claim exact tier reward once and settle cycle demotion", async () => {
  const verifiedAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();

  // Alice creates a normal user profile (no SVIP privileges)
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));

  // Non-admin CANNOT self-promote svipLevel or create svip_recharges
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      svipLevel: 1,
      svipCycleRechargeInr: 5000,
      svipCycleStartMs: 1700000000000,
      svipCycleEndMs: 1702592000000,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    alice.collection("svip_recharges").doc("rec_spoof_1").set({
      userId: ALICE_UID,
      numericId: "1234567890",
      displayName: "Aarav Sharma",
      amountInr: 5000,
      bonusCoinsGranted: 0,
      previousSvipLevel: 0,
      newSvipLevel: 1,
      cycleStartMs: 1700000000000,
      cycleEndMs: 1702592000000,
      actorUid: ALICE_UID,
      note: "Self spoof",
      createdAt: serverTimestamp(),
    })
  );

  const cycleStart = 1700000000000;
  const cycleEnd = cycleStart + 30 * 24 * 60 * 60 * 1000;

  // Verified admin CAN upgrade Alice to SVIP 1 on ₹5,000 recharge and log immutable svip_recharges doc
  await assertSucceeds(
    verifiedAdmin.collection("users").doc(ALICE_UID).update({
      svipLevel: 1,
      svipCycleRechargeInr: 0,
      svipCycleStartMs: cycleStart,
      svipCycleEndMs: cycleEnd,
      svipTotalRechargeInr: 5000,
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    verifiedAdmin.collection("svip_recharges").doc("rec_admin_1").set({
      userId: ALICE_UID,
      numericId: "1234567890",
      displayName: "Aarav Sharma",
      amountInr: 5000,
      bonusCoinsGranted: 0,
      previousSvipLevel: 0,
      newSvipLevel: 1,
      cycleStartMs: cycleStart,
      cycleEndMs: cycleEnd,
      actorUid: ADMIN_UID,
      note: "Admin verified ₹5,000 recharge",
      createdAt: serverTimestamp(),
    })
  );

  // svip_recharges is immutable; Alice can read hers, Bob cannot
  await assertFails(verifiedAdmin.collection("svip_recharges").doc("rec_admin_1").update({ amountInr: 10000 }));
  await assertSucceeds(alice.collection("svip_recharges").doc("rec_admin_1").get());
  await assertFails(bob.collection("svip_recharges").doc("rec_admin_1").get());

  // Inflated SVIP gold coin reward claim MUST fail
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      coins: 500 + 500000,
      svipClaimedRewardLevel: 1,
      svipClaimedRewardCycleMs: cycleStart,
      updatedAt: serverTimestamp(),
    })
  );

  // Wrong level or wrong cycle reward claim MUST fail
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      coins: 500 + 280000,
      svipClaimedRewardLevel: 2,
      svipClaimedRewardCycleMs: cycleStart,
      updatedAt: serverTimestamp(),
    })
  );

  // Exact SVIP 1 reward claim (+280,000 coins) SUCCEEDS, and resetting or spoofing cycle claim FAILS
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      coins: 500 + 280000,
      svipClaimedRewardLevel: 1,
      svipClaimedRewardCycleMs: cycleStart,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      coins: 500 + 280000 + 280000,
      svipClaimedRewardLevel: 1,
      svipClaimedRewardCycleMs: cycleStart + 1000,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      svipClaimedRewardLevel: 0,
      svipClaimedRewardCycleMs: 0,
      updatedAt: serverTimestamp(),
    })
  );

  // Alice CANNOT self-upgrade via cycle settlement, but CAN persist Star Neeche demotion (1 -> 0)
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      svipLevel: 2,
      svipCycleRechargeInr: 0,
      svipCycleStartMs: cycleEnd,
      svipCycleEndMs: cycleEnd + 30 * 24 * 60 * 60 * 1000,
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      svipLevel: 0,
      svipCycleRechargeInr: 0,
      svipCycleStartMs: 0,
      svipCycleEndMs: 0,
      updatedAt: serverTimestamp(),
    })
  );
});

// 22. Gift-to-Diamond 30% User / 70% System Cut & Store Diamond-to-Coin Exchange
test("Gift sender atomically credits exact 30% Diamonds to recipient (70% system cut) and recipient exchanges Diamonds to Coins in Store", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      ...validUserPayload(ALICE_UID),
      coins: 1500,
      diamonds: 0,
    })
  );
  await assertSucceeds(
    bob.collection("users").doc(BOB_UID).set({
      ...validUserPayload(BOB_UID),
      coins: 500,
      diamonds: 0,
    })
  );
  await assertSucceeds(alice.collection("rooms").doc("room_dmd_1").set(validRoomPayload(ALICE_UID, true)));

  // 1. Self-minting diamonds on profile creation or update MUST fail
  await assertFails(
    bob.collection("users").doc(BOB_UID).update({
      diamonds: 1000,
      updatedAt: serverTimestamp(),
    })
  );

  // 2. Spoofed cross-user diamond update without spending coins / creating matching gift_event MUST fail
  await assertFails(
    alice.collection("users").doc(BOB_UID).update({
      diamonds: 300,
      lastDiamondGiftEventId: "evt_fake",
      updatedAt: serverTimestamp(),
    })
  );

  // 3. Inflation attempt (giving Bob 100% = 1000 diamonds instead of 30% = 300 on a 1000-coin gift) MUST fail
  {
    const badBatch = alice.batch();
    badBatch.update(alice.collection("users").doc(ALICE_UID), {
      coins: 500,
      updatedAt: serverTimestamp(),
    });
    badBatch.set(alice.collection("gift_events").doc("evt_bad_100pct"), {
      roomId: "room_dmd_1",
      roomTitle: "Diamond Room",
      senderUid: ALICE_UID,
      senderName: "Aarav Sharma",
      senderAvatarUrl: "",
      recipientUid: BOB_UID,
      recipientName: "Bob",
      giftId: "g_1",
      giftName: "Rose",
      giftEmoji: "🌹",
      giftMediaUrl: "",
      giftMediaType: "emoji",
      coinCost: 1000,
      quantity: 1,
      diamondsAwarded: 300,
      systemCutCoins: 700,
      isPublic: true,
      createdAt: serverTimestamp(),
    });
    badBatch.update(alice.collection("users").doc(BOB_UID), {
      diamonds: 1000,
      lastDiamondGiftEventId: "evt_bad_100pct",
      updatedAt: serverTimestamp(),
    });
    await assertFails(badBatch.commit());
  }

  // 4. Valid atomic gift: Alice spends 1000 coins -> Bob receives exact 300 Diamonds (30%), 700 (70%) system cut
  {
    const okBatch = alice.batch();
    okBatch.update(alice.collection("users").doc(ALICE_UID), {
      coins: 500,
      updatedAt: serverTimestamp(),
    });
    okBatch.set(alice.collection("gift_events").doc("evt_ok_30pct"), {
      roomId: "room_dmd_1",
      roomTitle: "Diamond Room",
      senderUid: ALICE_UID,
      senderName: "Aarav Sharma",
      senderAvatarUrl: "",
      recipientUid: BOB_UID,
      recipientName: "Bob",
      giftId: "g_1",
      giftName: "Rose",
      giftEmoji: "🌹",
      giftMediaUrl: "",
      giftMediaType: "emoji",
      coinCost: 1000,
      quantity: 1,
      diamondsAwarded: 300,
      systemCutCoins: 700,
      isPublic: true,
      createdAt: serverTimestamp(),
    });
    okBatch.update(alice.collection("users").doc(BOB_UID), {
      diamonds: 300,
      lastDiamondGiftEventId: "evt_ok_30pct",
      updatedAt: serverTimestamp(),
    });
    await assertSucceeds(okBatch.commit());
  }

  // 5. Replaying evt_ok_30pct again MUST fail
  {
    const replayBatch = alice.batch();
    replayBatch.update(alice.collection("users").doc(ALICE_UID), {
      coins: 400,
      updatedAt: serverTimestamp(),
    });
    replayBatch.update(alice.collection("users").doc(BOB_UID), {
      diamonds: 600,
      lastDiamondGiftEventId: "evt_ok_30pct",
      updatedAt: serverTimestamp(),
    });
    await assertFails(replayBatch.commit());
  }

  // 6. Store exchange: Inflated coin gain (300 diamonds -> 500 coins) MUST fail
  await assertFails(
    bob.collection("users").doc(BOB_UID).update({
      diamonds: 0,
      coins: 500 + 500,
      updatedAt: serverTimestamp(),
    })
  );

  // 7. Store exchange: Valid 1:1 exchange (200 diamonds -> +200 coins; 100 diamonds remain, 700 coins) SUCCEEDS
  await assertSucceeds(
    bob.collection("users").doc(BOB_UID).update({
      diamonds: 100,
      coins: 500 + 200,
      updatedAt: serverTimestamp(),
    })
  );
});

// 23. Shared Recharge Payment Screenshots (recharge_receipts): user submission with ID, privacy isolation & Admin moderation
test("Users submit pending recharge_receipts with their 10-digit ID; non-admins cannot read/approve others; verified admin lists, credits & deletes", async () => {
  const verifiedAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const unauth = testEnv.unauthenticatedContext().firestore();

  const validReceipt = {
    userId: ALICE_UID,
    numericId: "4829103756",
    displayName: "Aarav Sharma",
    userEmail: "alice@gmail.com",
    avatarUrl: "",
    screenshotUrl: "https://proj.supabase.co/storage/v1/object/public/swarroom-media/recharge_receipts/r1.jpg",
    packId: "pack_60",
    packLabel: "₹60 (6,000 कॉइंस)",
    note: "शेयर शीट से भेजा गया स्क्रीनशॉट",
    status: "pending",
    creditedByUid: "",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };

  // Unauthenticated, cross-UID spoof, invalid numericId, or pre-credited create MUST fail
  await assertFails(unauth.collection("recharge_receipts").doc("rcpt_1").set(validReceipt));
  await assertFails(bob.collection("recharge_receipts").doc("rcpt_spoof").set(validReceipt));
  await assertFails(
    alice.collection("recharge_receipts").doc("rcpt_bad_id").set({
      ...validReceipt,
      numericId: "12345",
    })
  );
  await assertFails(
    alice.collection("recharge_receipts").doc("rcpt_bad_status").set({
      ...validReceipt,
      status: "credited",
      creditedByUid: ALICE_UID,
    })
  );

  // Alice creates valid pending screenshot receipt with her 10-digit ID
  await assertSucceeds(alice.collection("recharge_receipts").doc("rcpt_1").set(validReceipt));

  // Alice can read/list her own receipts; Bob CANNOT read Alice's receipt or list all receipts
  await assertSucceeds(alice.collection("recharge_receipts").doc("rcpt_1").get());
  await assertSucceeds(alice.collection("recharge_receipts").where("userId", "==", ALICE_UID).get());
  await assertFails(bob.collection("recharge_receipts").doc("rcpt_1").get());
  await assertFails(bob.collection("recharge_receipts").get());

  // Non-admin Alice or Bob CANNOT approve/update or delete the receipt
  await assertFails(
    alice.collection("recharge_receipts").doc("rcpt_1").update({
      status: "credited",
      creditedByUid: ALICE_UID,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(alice.collection("recharge_receipts").doc("rcpt_1").delete());
  await assertFails(bob.collection("recharge_receipts").doc("rcpt_1").delete());

  // Verified Admin CAN list all uploaded screenshots, mark as credited, and delete
  await assertSucceeds(verifiedAdmin.collection("recharge_receipts").get());
  await assertSucceeds(
    verifiedAdmin.collection("recharge_receipts").doc("rcpt_1").update({
      status: "credited",
      creditedByUid: ADMIN_UID,
      note: "₹60 पैक क्रेडिट किया गया",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(verifiedAdmin.collection("recharge_receipts").doc("rcpt_1").delete());
});




