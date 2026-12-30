const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_story_123";
const BOB_UID = "bob_story_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProjectPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "जादुई आम का पेड़",
    scriptInput: "एक छोटे से गाँव में आरव को एक चमकता हुआ जादुई आम का पेड़ मिला।",
    logline: "आरव की दयालुता से पूरा गाँव रोशन हो जाता है।",
    moral: "बाँटने से खुशियाँ बढ़ती हैं।",
    style: "PIXAR_3D",
    targetDurationSec: 60,
    musicMood: "MAGIC",
    musicEnabled: true,
    musicVolume: 0.25,
    voiceEnabled: true,
    voiceSpeed: 1.0,
    voicePitch: 1.0,
    subtitlesEnabled: true,
    subtitleStyle: "CINEMA_BAR",
    status: "STORYBOARD_READY",
    characters: [
      {
        charId: "char_1",
        name: "आरव",
        role: "मुख्य किरदार",
        ageAndSpecies: "8 year old Indian boy",
        faceAndHair: "Warm round face, big dark brown expressive eyes, messy dark hair",
        outfitAndColors: "Saffron quilted vest over teal cotton kurta, brown trousers",
        signatureProps: "Small leather satchel with brass compass badge",
        bodyProportions: "Stylized Pixar child proportions, slightly oversized head",
        expressionStyle: "Cheerful, curious, warm smile",
        consistencyToken: "ARAV-SAFFRON-TEAL-01",
        masterPrompt: "3D Pixar character Aarav, 8 year old Indian boy, saffron vest over teal kurta",
        portraitFileName: "",
      },
    ],
    scenes: [
      {
        sceneId: "scene_1",
        sceneNumber: 1,
        title: "गाँव की सुनहरी सुबह",
        durationSec: 10,
        narrationHi: "एक सुनहरी सुबह, छोटे से गाँव में आरव जंगल की ओर निकल पड़ा।",
        subtitleHi: "आरव सुनहरी सुबह जंगल की ओर निकला।",
        cameraAngle: "WIDE_SHOT",
        settingAndLighting: "Warm sunrise Indian village edge, golden mist",
        actionDescription: "Aarav walks cheerfully holding his satchel strap",
        characterIds: ["char_1"],
        visualPrompt: "Aarav walking on a sunny forest path near village huts",
        animateWithVeo: true,
        veoMotionPrompt: "Slow forward dolly camera push-in as golden dust drifts",
        imageFileName: "",
      },
    ],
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

test("Unauthenticated user cannot read or write story projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/projects`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").set(validProjectPayload(ALICE_UID))
  );
});

test("Owner can list empty collection, create, partial update, and delete project", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectsRef = aliceDb.collection(`users/${ALICE_UID}/projects`);

  // Empty subcollection list must succeed
  await assertSucceeds(projectsRef.get());

  // Create valid project (no @DocumentId `id` field)
  await assertSucceeds(projectsRef.doc("proj_1").set(validProjectPayload(ALICE_UID)));

  // Partial update of mutable fields succeeds
  await assertSucceeds(
    projectsRef.doc("proj_1").update({
      title: "जादुई आम का पेड़ (Edited)",
      status: "EXPORTED",
      lastExportFileName: "story_proj_1.mp4",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field update fails
  await assertFails(
    projectsRef.doc("proj_1").update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    projectsRef.doc("proj_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete succeeds
  await assertSucceeds(projectsRef.doc("proj_1").delete());
});

test("Cross-user access and tampered payloads are rejected", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection(`users/${BOB_UID}/projects`)
      .doc("bob_proj")
      .set(validProjectPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Cross-user read/list/write/delete denied
  await assertFails(aliceDb.collection(`users/${BOB_UID}/projects`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/projects`).doc("bob_proj").get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/projects`).doc("bob_proj").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection(`users/${BOB_UID}/projects`).doc("bob_proj").delete());

  // Spoofed userId denied
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("spoof_1").set(validProjectPayload(BOB_UID))
  );

  // Future timestamp denied
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/projects`)
      .doc("future_1")
      .set(validProjectPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Unexpected @DocumentId `id` field denied
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/projects`)
      .doc("with_id")
      .set(validProjectPayload(ALICE_UID, { id: "with_id" }))
  );

  // Invalid style enum denied
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/projects`)
      .doc("bad_enum")
      .set(validProjectPayload(ALICE_UID, { style: "ANIME_99" }))
  );
});
