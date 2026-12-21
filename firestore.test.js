const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_elec_1";
const BOB_UID = "bob_elec_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function blueprintPayload(userId, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId,
    title: "Residencia Norte",
    clientName: "Familia Pérez",
    location: "Av. Central 124",
    engineerName: "Ing. Carlos López",
    voltageV: 127,
    phaseConfig: "1F+N+T",
    powerFactor: 0.9,
    scaleLabel: "1:50",
    widthMeters: 12.0,
    heightMeters: 9.0,
    sheetStyle: "WHITE_CAD",
    componentCount: 0,
    wireCount: 0,
    roomCount: 0,
    totalWatts: 0.0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function componentPayload(userId, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId,
    typeKey: "LIGHT_LED_CEILING",
    label: "L1",
    circuitName: "C1",
    xMeters: 2.5,
    yMeters: 3.0,
    rotationDeg: 0,
    powerWatts: 18.0,
    breakerAmps: 15,
    wireGauge: "#14 AWG (2.5 mm²)",
    mountHeightM: 2.6,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function wirePayload(userId, fromId, toId, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId,
    fromComponentId: fromId,
    toComponentId: toId,
    circuitType: "LIGHTING",
    circuitName: "C1",
    wireGauge: "#14 AWG (2.5 mm²)",
    conduitSpec: "EMT 1/2\"",
    orthogonal: true,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function roomPayload(userId, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId,
    name: "Sala",
    xMeters: 1.0,
    yMeters: 1.0,
    widthMeters: 4.5,
    heightMeters: 3.5,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot list, read, or write blueprints", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("blueprints").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("blueprints").doc("bp_1")
      .set(blueprintPayload(ALICE_UID))
  );
});

test("Owner can create, list, update, and delete blueprint and subcollections", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bpRef = db.collection("users").doc(ALICE_UID).collection("blueprints").doc("bp_1");

  await assertSucceeds(bpRef.set(blueprintPayload(ALICE_UID)));
  await assertSucceeds(db.collection("users").doc(ALICE_UID).collection("blueprints").get());

  await assertSucceeds(bpRef.update({
    title: "Residencia Norte Rev. 2",
    componentCount: 2,
    totalWatts: 198.0,
    updatedAt: new Date(Date.now() - 1000),
  }));

  const comp1 = bpRef.collection("components").doc("c_1");
  const comp2 = bpRef.collection("components").doc("c_2");
  await assertSucceeds(comp1.set(componentPayload(ALICE_UID)));
  await assertSucceeds(comp2.set(componentPayload(ALICE_UID, { typeKey: "OUTLET_DUPLEX", label: "TC1", powerWatts: 180.0 })));
  await assertSucceeds(bpRef.collection("components").get());

  const wireRef = bpRef.collection("wires").doc("w_1");
  await assertSucceeds(wireRef.set(wirePayload(ALICE_UID, "c_1", "c_2")));
  await assertSucceeds(bpRef.collection("wires").get());

  const roomRef = bpRef.collection("rooms").doc("r_1");
  await assertSucceeds(roomRef.set(roomPayload(ALICE_UID)));
  await assertSucceeds(bpRef.collection("rooms").get());

  await assertSucceeds(wireRef.delete());
  await assertSucceeds(comp1.delete());
  await assertSucceeds(roomRef.delete());
  await assertSucceeds(bpRef.delete());
});

test("Cross-user read/write isolation is strictly enforced", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("blueprints").doc("bob_bp")
      .set(blueprintPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobBp = aliceDb.collection("users").doc(BOB_UID).collection("blueprints").doc("bob_bp");
  await assertFails(bobBp.get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("blueprints").get());
  await assertFails(bobBp.update({ title: "Hijacked", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobBp.delete());
});

test("Invalid fields, ghost keys, future timestamps, and immutable mutations are rejected", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bpRef = db.collection("users").doc(ALICE_UID).collection("blueprints").doc("bp_bad");

  // Extra @DocumentId "id" key
  await assertFails(bpRef.set(blueprintPayload(ALICE_UID, { id: "bp_bad" })));
  // Ghost field
  await assertFails(bpRef.set(blueprintPayload(ALICE_UID, { isAdmin: true })));
  // Future timestamp
  await assertFails(bpRef.set(blueprintPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })));
  // Invalid phaseConfig
  await assertFails(bpRef.set(blueprintPayload(ALICE_UID, { phaseConfig: "4F+X" })));
  // Self-loop wire
  await assertFails(bpRef.collection("wires").doc("w_loop").set(wirePayload(ALICE_UID, "c_1", "c_1")));

  // Valid create then illegal createdAt mutation
  await assertSucceeds(bpRef.set(blueprintPayload(ALICE_UID)));
  await assertFails(bpRef.update({ createdAt: new Date(Date.now() - 100), updatedAt: new Date(Date.now() - 100) }));
  await assertFails(bpRef.update({ userId: BOB_UID, updatedAt: new Date(Date.now() - 100) }));
});
