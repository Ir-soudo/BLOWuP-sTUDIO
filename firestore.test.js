const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_1";
const BOB_UID = "bob_creator_2";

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

function buildValidScript(uid, ts) {
  return {
    userId: uid,
    title: "3 secrets pour percer sur TikTok",
    niche: "Business en ligne",
    platform: "TIKTOK",
    format: "Liste / Top 3",
    durationSec: 45,
    hooks: [
      "Arrete de poster au hasard.",
      "Voici pourquoi tes vues bloquent a 200.",
      "Teste ca sur ta prochaine video.",
    ],
    body: "Etape 1 : capte l'attention des la premiere seconde...",
    cta: "Abonne-toi pour la partie 2.",
    filmingTips: "Plan poitrine, lumiere naturelle, coupe toutes les pauses.",
    caption: "Applique cette methode des ce soir !",
    hashtags: ["#tiktokfr", "#createur", "#viral"],
    viralScore: 88,
    filmed: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function buildValidAnalysis(uid, ts) {
  return {
    userId: uid,
    sourceTitle: "Video facecam routine matin",
    platform: "INSTAGRAM",
    analysisMode: "VIDEO",
    overallScore: 76,
    hookScore: 68,
    retentionScore: 79,
    shareScore: 81,
    strengths: ["Bonne energie face camera", "Sujet clair"],
    improvements: ["Raccourcir l'intro de 2 secondes", "Ajouter un sous-titre choc"],
    rewrittenHook: "Tu perds 80% de tes abonnes dans les 2 premieres secondes.",
    optimizedCaption: "La verite sur l'algorithme Reels cette semaine.",
    hashtags: ["#reelsfr", "#croissance"],
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("scripts").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("scripts")
      .doc("script_1")
      .set(buildValidScript(ALICE_UID, ts))
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("profile")
      .doc("settings")
      .get()
  );
});

test("Owner can create, list, partially update, and delete ViralScript", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const scriptRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("scripts")
    .doc("script_1");

  await assertSucceeds(scriptRef.set(buildValidScript(ALICE_UID, created)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scripts").get()
  );

  // Mark filmed partial update
  await assertSucceeds(
    scriptRef.update({
      filmed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field & immutable createdAt tampering
  await assertFails(
    scriptRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    scriptRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject extra @DocumentId 'id' field on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("scripts")
      .doc("script_2")
      .set({
        id: "script_2",
        ...buildValidScript(ALICE_UID, created),
      })
  );

  await assertSucceeds(scriptRef.delete());
});

test("Owner can create and query VideoAnalysis and CreatorProfile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("profile")
      .doc("settings")
      .set({
        userId: ALICE_UID,
        niche: "Tech & IA",
        primaryPlatform: "YOUTUBE",
        targetAudience: "Entrepreneurs francophones",
        creatorTone: "Dynamique et direct",
        weeklyGoal: 5,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("analyses")
      .doc("analysis_1")
      .set(buildValidAnalysis(ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("analyses").get()
  );
});

test("Cross-user access and future timestamps are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("scripts")
      .doc("script_a")
      .set(buildValidScript(ALICE_UID, created))
  );

  // Bob cannot read or write Alice's scripts or analyses
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("scripts").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("scripts")
      .doc("script_a")
      .update({ filmed: true, updatedAt: new Date(Date.now() - 1000) })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("scripts")
      .doc("script_future")
      .set(buildValidScript(ALICE_UID, new Date(Date.now() + 60000)))
  );
});
