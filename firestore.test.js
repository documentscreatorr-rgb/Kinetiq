const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-kinetiq-b92dc2ff-4819-4172-87d2-2fe9a1983c2e";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

let testEnv;

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function futureDate(offsetMs = 60000) {
  return new Date(Date.now() + offsetMs);
}

function validUserProfile(uid, overrides = {}) {
  const ts = pastDate(5000);
  return {
    userId: uid,
    displayName: "Alex Rivera",
    handle: "@alexrivera",
    bio: "Indie filmmaker",
    email: "alex@example.com",
    photoUrl: "https://example.com/avatar.jpg",
    themeMode: "DARK",
    autoplayNext: true,
    defaultQuality: "AUTO",
    premiumStatus: "FREE",
    youtubeChannelConnected: false,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validPlatformVideo(uid, overrides = {}) {
  const ts = pastDate(5000);
  return {
    ownerUid: uid,
    creatorId: uid,
    creatorName: "Alex Rivera",
    creatorAvatarUrl: "https://example.com/avatar.jpg",
    title: "Alpine Timelapse 4K",
    description: "Shot on location in the Alps.",
    category: "Travel",
    tags: ["nature", "4k"],
    streamUrl: "https://example.com/video.mp4",
    downloadableUrl: "https://example.com/video.mp4",
    thumbnailUrl: "https://example.com/thumb.jpg",
    durationSeconds: 185,
    shortForm: false,
    downloadAllowed: true,
    visibility: "PUBLIC",
    viewsCount: 0,
    likesCount: 0,
    dislikesCount: 0,
    commentsCount: 0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DATABASE_ID,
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

test("unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc("alice").get());
  await assertFails(unauth.collection("users").doc("alice").set(validUserProfile("alice")));
  await assertFails(unauth.collection("videos").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauth.collection("creators").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauth.collection("videos").doc("vid1").set(validPlatformVideo("alice")));
});

test("user profile enforces ownership, no list, and blocks premium self-escalation", async () => {
  const alice = testEnv.authenticatedContext("alice").firestore();
  const bob = testEnv.authenticatedContext("bob").firestore();

  // Valid create
  await assertSucceeds(alice.collection("users").doc("alice").set(validUserProfile("alice")));

  // Cannot create with premiumStatus != FREE
  await assertFails(
    bob.collection("users").doc("bob").set(validUserProfile("bob", { premiumStatus: "ACTIVE_ANNUAL" }))
  );

  // Cannot create with future timestamp
  await assertFails(
    bob.collection("users").doc("bob").set(validUserProfile("bob", { createdAt: futureDate() }))
  );

  // Cannot create with unexpected @DocumentId field "id"
  await assertFails(
    bob.collection("users").doc("bob").set(validUserProfile("bob", { id: "bob" }))
  );

  // Cannot list /users
  await assertFails(alice.collection("users").get());

  // Cross-user read/update/delete denied
  await assertFails(bob.collection("users").doc("alice").get());
  await assertFails(
    bob.collection("users").doc("alice").update({ displayName: "Hacked", updatedAt: pastDate(500) })
  );
  await assertFails(bob.collection("users").doc("alice").delete());

  // Owner valid partial update (mirrors KinetiqRepository.updateUserProfile)
  await assertSucceeds(
    alice.collection("users").doc("alice").update({
      displayName: "Alex R.",
      handle: "@alexr",
      bio: "Updated bio",
      themeMode: "LIGHT",
      autoplayNext: false,
      defaultQuality: "720P",
      updatedAt: pastDate(500),
    })
  );

  // Owner cannot self-escalate premiumStatus or mutate createdAt
  await assertFails(
    alice.collection("users").doc("alice").update({
      premiumStatus: "ACTIVE_MONTHLY",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    alice.collection("users").doc("alice").update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Owner can delete own profile
  await assertSucceeds(alice.collection("users").doc("alice").delete());
});

test("creators enforce ownership, verified=false on create, and filtered list", async () => {
  const alice = testEnv.authenticatedContext("alice").firestore();
  const bob = testEnv.authenticatedContext("bob").firestore();
  const ts = pastDate(5000);

  const creatorPayload = {
    ownerUid: "alice",
    name: "Studio Alice",
    handle: "@studioalice",
    description: "Cinema & sound",
    avatarUrl: "https://example.com/a.jpg",
    visibility: "PUBLIC",
    verified: false,
    subscriberCount: 0,
    videoCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };

  await assertFails(alice.collection("creators").doc("c1").set({ ...creatorPayload, verified: true }));
  await assertSucceeds(alice.collection("creators").doc("c1").set(creatorPayload));

  // Unfiltered list denied; filtered PUBLIC allowed
  await assertFails(bob.collection("creators").get());
  await assertSucceeds(bob.collection("creators").where("visibility", "==", "PUBLIC").get());

  // Non-owner cannot update or delete
  await assertFails(bob.collection("creators").doc("c1").update({ name: "Spoof", updatedAt: pastDate(500) }));
  await assertFails(bob.collection("creators").doc("c1").delete());

  // Owner cannot escalate verified
  await assertFails(alice.collection("creators").doc("c1").update({ verified: true, updatedAt: pastDate(500) }));

  // Owner can update metadata
  await assertSucceeds(alice.collection("creators").doc("c1").update({ name: "Alice Films", updatedAt: pastDate(500) }));
});

test("videos enforce ownership, filtered list, private visibility, and public counter updates", async () => {
  const alice = testEnv.authenticatedContext("alice").firestore();
  const bob = testEnv.authenticatedContext("bob").firestore();

  await assertSucceeds(alice.collection("videos").doc("v_pub").set(validPlatformVideo("alice")));
  await assertSucceeds(
    alice.collection("videos").doc("v_priv").set(validPlatformVideo("alice", { visibility: "PRIVATE" }))
  );

  // Unfiltered list denied
  await assertFails(bob.collection("videos").get());

  // Filtered PUBLIC and owner queries succeed (mirrors KinetiqRepository)
  await assertSucceeds(bob.collection("videos").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(alice.collection("videos").where("ownerUid", "==", "alice").get());

  // Cross-user read of PRIVATE denied, owner allowed
  await assertFails(bob.collection("videos").doc("v_priv").get());
  await assertSucceeds(alice.collection("videos").doc("v_priv").get());

  // Bob can update view count on PUBLIC video, cannot edit title or delete
  await assertSucceeds(
    bob.collection("videos").doc("v_pub").update({
      viewsCount: 1,
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    bob.collection("videos").doc("v_pub").update({
      title: "Hijacked",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(bob.collection("videos").doc("v_pub").delete());

  // Owner can update allowed metadata (mirrors KinetiqRepository.updatePlatformVideo)
  await assertSucceeds(
    alice.collection("videos").doc("v_pub").update({
      title: "Alpine Timelapse 4K Director Cut",
      description: "Updated",
      category: "Nature",
      visibility: "UNLISTED",
      downloadAllowed: false,
      updatedAt: pastDate(300),
    })
  );

  // Initial non-zero views rejected
  await assertFails(
    alice.collection("videos").doc("v_bad").set(validPlatformVideo("alice", { viewsCount: 500 }))
  );

  // Owner can delete own video
  await assertSucceeds(alice.collection("videos").doc("v_priv").delete());
});

test("comments enforce filtered list, author ownership, and likesCount updates", async () => {
  const alice = testEnv.authenticatedContext("alice").firestore();
  const bob = testEnv.authenticatedContext("bob").firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    alice.collection("videos").doc("v1").collection("comments").doc("cm1").set({
      videoId: "v1",
      authorUid: "alice",
      authorName: "Alice",
      authorAvatarUrl: "",
      parentCommentId: "",
      body: "Amazing cinematography!",
      likesCount: 0,
      moderationStatus: "VISIBLE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unfiltered list denied, filtered VISIBLE allowed
  await assertFails(bob.collection("videos").doc("v1").collection("comments").get());
  await assertSucceeds(
    bob.collection("videos").doc("v1").collection("comments").where("moderationStatus", "==", "VISIBLE").get()
  );

  // Bob can like, cannot edit body or delete
  await assertSucceeds(
    bob.collection("videos").doc("v1").collection("comments").doc("cm1").update({
      likesCount: 1,
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    bob.collection("videos").doc("v1").collection("comments").doc("cm1").update({
      body: "Edited by Bob",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(bob.collection("videos").doc("v1").collection("comments").doc("cm1").delete());

  // Alice can edit body and delete
  await assertSucceeds(
    alice.collection("videos").doc("v1").collection("comments").doc("cm1").update({
      body: "Thanks!",
      updatedAt: pastDate(300),
    })
  );
  await assertSucceeds(alice.collection("videos").doc("v1").collection("comments").doc("cm1").delete());
});

test("user subcollections mirror Kotlin payloads and block cross-user access", async () => {
  const alice = testEnv.authenticatedContext("alice").firestore();
  const bob = testEnv.authenticatedContext("bob").firestore();
  const ts = pastDate(5000);
  const tsNow = pastDate(500);

  // Subscriptions (including single-field notificationsEnabled update from KinetiqRepository)
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("subscriptions").doc("ch_1").set({
      channelId: "ch_1",
      source: "PLATFORM",
      name: "Kinetiq Studio",
      handle: "@kinetiq",
      avatarUrl: "",
      notificationsEnabled: true,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("subscriptions").doc("ch_1").update({
      notificationsEnabled: false,
    })
  );
  await assertFails(bob.collection("users").doc("alice").collection("subscriptions").get());

  // Playlists & entries
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("playlists").doc("pl_1").set({
      name: "Watch Later",
      description: "Saved favorites",
      visibility: "PRIVATE",
      itemCount: 0,
      coverUrl: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("playlists").doc("pl_1").collection("entries").doc("platform_v1").set({
      videoKey: "platform_v1",
      source: "PLATFORM",
      title: "Sample Film",
      creatorName: "Studio",
      thumbnailUrl: "",
      durationSeconds: 120,
      streamUrl: "https://example.com/v1.mp4",
      externalUrl: "",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("playlists").doc("pl_1").update({
      itemCount: 1,
      coverUrl: "https://example.com/thumb.jpg",
      updatedAt: tsNow,
    })
  );
  await assertFails(
    alice.collection("users").doc("alice").collection("playlists").doc("pl_1").collection("entries").doc("platform_v1").update({
      title: "New",
    })
  );
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("playlists").doc("pl_1").collection("entries").doc("platform_v1").delete()
  );
  await assertFails(bob.collection("users").doc("alice").collection("playlists").get());

  // Watch history
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("watchHistory").doc("platform_v1").set({
      videoKey: "platform_v1",
      source: "PLATFORM",
      title: "Sample Film",
      creatorName: "Studio",
      thumbnailUrl: "",
      streamUrl: "https://example.com/v1.mp4",
      positionMs: 12000,
      durationMs: 120000,
      lastWatchedAt: ts,
    })
  );
  await assertFails(bob.collection("users").doc("alice").collection("watchHistory").doc("platform_v1").get());

  // Saved videos
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("savedVideos").doc("youtube_abc123").set({
      videoKey: "youtube_abc123",
      source: "YOUTUBE",
      title: "YT Reference",
      creatorName: "YT Channel",
      thumbnailUrl: "",
      streamUrl: "",
      durationSeconds: 300,
      saved: true,
      reaction: "LIKE",
      downloadAllowed: false,
      updatedAt: ts,
    })
  );
  await assertFails(bob.collection("users").doc("alice").collection("savedVideos").get());

  // Search history (immutable)
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("searchHistory").doc("blender").set({
      query: "blender",
      scope: "ALL",
      searchedAt: ts,
    })
  );
  await assertFails(
    alice.collection("users").doc("alice").collection("searchHistory").doc("blender").update({
      query: "edited",
    })
  );

  // Notifications (only `read` updatable)
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("notifications").doc("n1").set({
      kind: "UPLOAD",
      title: "Video published",
      body: "Now live",
      targetId: "v1",
      read: false,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("notifications").doc("n1").update({ read: true })
  );
  await assertFails(
    alice.collection("users").doc("alice").collection("notifications").doc("n1").update({ title: "Tampered" })
  );

  // Downloads
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("downloads").doc("v1").set({
      videoId: "v1",
      title: "Sample Film",
      creatorName: "Studio",
      thumbnailUrl: "",
      qualityLabel: "720p",
      localPath: "",
      bytesDownloaded: 0,
      totalBytes: 1000000,
      status: "QUEUED",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("downloads").doc("v1").update({
      localPath: "/files/v1.mp4",
      bytesDownloaded: 500000,
      totalBytes: 1000000,
      status: "DOWNLOADING",
      updatedAt: tsNow,
    })
  );

  // Reports (create-only, no update/delete)
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("reports").doc("r1").set({
      targetType: "VIDEO",
      targetId: "v99",
      reason: "Spam",
      details: "Suspicious links",
      createdAt: ts,
    })
  );
  await assertFails(
    alice.collection("users").doc("alice").collection("reports").doc("r1").update({ reason: "Other" })
  );
  await assertFails(
    alice.collection("users").doc("alice").collection("reports").doc("r1").delete()
  );

  // Blocked users (create/delete, no update)
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("blockedUsers").doc("spammer").set({
      targetUid: "spammer",
      displayName: "Spammer",
      createdAt: ts,
    })
  );
  await assertFails(
    alice.collection("users").doc("alice").collection("blockedUsers").doc("spammer").update({
      displayName: "X",
    })
  );
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("blockedUsers").doc("spammer").delete()
  );

  // YouTube connection state
  await assertSucceeds(
    alice.collection("users").doc("alice").collection("youtubeConnection").doc("state").set({
      connected: false,
      channelId: "",
      channelTitle: "",
      channelAvatarUrl: "",
      subscriberCount: 0,
      scopeGranted: false,
      updatedAt: ts,
    })
  );
  await assertFails(
    bob.collection("users").doc("alice").collection("youtubeConnection").doc("state").get()
  );
});
