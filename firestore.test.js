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

// --- Electrical panel designer security and persistence tests ---
function panelPayload(userId, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId,
    name: "Arranque motor trifásico",
    description: "Tablero de prueba",
    kind: "MOTOR_THREE_PHASE",
    linkedBlueprintId: "",
    enclosureWidthMm: 600,
    enclosureHeightMm: 800,
    enclosureDepthMm: 250,
    viewMode: "CAD",
    componentCount: 0,
    connectionCount: 0,
    schemaVersion: 1,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function panelComponentPayload(userId, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId,
    catalogId: "contactor-3p",
    category: "CONTACTOR",
    name: "Contactor principal",
    manufacturer: "Genérico",
    model: "3P-18A",
    asset3d: "models/contactor.glb",
    datasheetUrl: "",
    dataVerified: false,
    xMm: 100,
    yMm: 120,
    zMm: 0,
    rotationXDeg: 0,
    rotationYDeg: 0,
    rotationZDeg: 0,
    widthMm: 45,
    heightMm: 80,
    depthMm: 70,
    terminalIds: ["1L1", "3L2", "5L3", "2T1", "4T2", "6T3"],
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function panelConnectionPayload(userId, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId,
    fromComponentId: "component_1",
    fromTerminalId: "1L1",
    toComponentId: "component_2",
    toTerminalId: "2T1",
    circuitKind: "POWER",
    conductorColor: "#D97706",
    conductorSectionMm2: 2.5,
    routePoints: [{ x: 10, y: 20, z: 0 }, { x: 30, y: 40, z: 0 }],
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test("Unauthenticated users cannot list, read, or create electrical panels", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const panels = db.collection("users").doc(ALICE_UID).collection("panels");
  await assertFails(panels.get());
  await assertFails(panels.doc("panel_1").get());
  await assertFails(panels.doc("panel_1").set(panelPayload(ALICE_UID)));
});

test("Panel owner can create, list, update, and persist panel components and connections", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const panelRef = db.collection("users").doc(ALICE_UID).collection("panels").doc("panel_1");

  await assertSucceeds(panelRef.set(panelPayload(ALICE_UID)));
  await assertSucceeds(db.collection("users").doc(ALICE_UID).collection("panels").get());

  const component1 = panelRef.collection("components").doc("component_1");
  const component2 = panelRef.collection("components").doc("component_2");
  await assertSucceeds(component1.set(panelComponentPayload(ALICE_UID)));
  await assertSucceeds(component2.set(panelComponentPayload(ALICE_UID, {
    catalogId: "motor-3p",
    category: "MOTOR",
    name: "Motor trifásico",
  })));
  await assertSucceeds(panelRef.collection("components").get());

  const connectionRef = panelRef.collection("connections").doc("connection_1");
  await assertSucceeds(connectionRef.set(panelConnectionPayload(ALICE_UID)));
  await assertSucceeds(panelRef.collection("connections").get());

  await assertSucceeds(panelRef.update({
    componentCount: 2,
    connectionCount: 1,
    viewMode: "REALISTIC",
    updatedAt: new Date(Date.now() - 1000),
  }));

  const persistedPanel = await panelRef.get();
  const persistedComponents = await panelRef.collection("components").get();
  const persistedConnections = await panelRef.collection("connections").get();
  if (!persistedPanel.exists || persistedComponents.size !== 2 || persistedConnections.size !== 1) {
    throw new Error("Panel data did not persist as expected.");
  }
  await assertSucceeds(connectionRef.delete());
  await assertSucceeds(component1.delete());
  await assertSucceeds(component2.delete());
  await assertSucceeds(panelRef.delete());
});

test("Electrical panels and their subcollections are isolated between users", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const bobPanel = ctx.firestore().collection("users").doc(BOB_UID)
      .collection("panels").doc("bob_panel");
    await bobPanel.set(panelPayload(BOB_UID));
    await bobPanel.collection("components").doc("bob_component")
      .set(panelComponentPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobPanel = aliceDb.collection("users").doc(BOB_UID)
    .collection("panels").doc("bob_panel");
  await assertFails(bobPanel.get());
  await assertFails(bobPanel.collection("components").get());
  await assertFails(bobPanel.update({
    name: "Panel intervenido",
    updatedAt: new Date(Date.now() - 1000),
  }));
  await assertFails(bobPanel.delete());
});

test("Manufacturer datasheet metadata persists and rejects untrusted URLs", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const panelRef = db.collection("users").doc(ALICE_UID).collection("panels").doc("panel_datasheet");
  await assertSucceeds(panelRef.set(panelPayload(ALICE_UID)));

  const verifiedRef = panelRef.collection("components").doc("schneider_breaker");
  await assertSucceeds(verifiedRef.set(panelComponentPayload(ALICE_UID, {
    catalogId: "schneider.acti9.a9f44310",
    name: "Interruptor iC60N 3P 10 A curva C",
    manufacturer: "Schneider Electric",
    model: "A9F44310",
    datasheetUrl: "https://www.se.com/uk/en/product/A9F44310/acti9-ic60n-3p-10a-c-miniature-circuit-breaker/",
    dataVerified: true,
    widthMm: 54,
    heightMm: 85,
    depthMm: 78.5,
    terminalIds: ["1", "3", "5", "2", "4", "6"],
  })));

  const saved = await verifiedRef.get();
  if (saved.data().model !== "A9F44310" || saved.data().dataVerified !== true ||
      !saved.data().datasheetUrl.includes("se.com")) {
    throw new Error("Manufacturer source metadata was not persisted.");
  }

  await assertFails(panelRef.collection("components").doc("untrusted_source").set(
    panelComponentPayload(ALICE_UID, {
      datasheetUrl: "https://example.invalid/fake-datasheet",
      dataVerified: true,
    })
  ));
});

test("Invalid panel dimensions, ownership changes, unknown fields, and malformed wiring are rejected", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const panels = db.collection("users").doc(ALICE_UID).collection("panels");
  await assertFails(panels.doc("bad_dimensions").set(
    panelPayload(ALICE_UID, { enclosureWidthMm: 20 })
  ));
  await assertFails(panels.doc("bad_kind").set(
    panelPayload(ALICE_UID, { kind: "UNSUPPORTED_STARTER" })
  ));
  await assertFails(panels.doc("ghost_field").set(
    panelPayload(ALICE_UID, { isAdmin: true })
  ));

  const panelRef = panels.doc("panel_valid");
  await assertSucceeds(panelRef.set(panelPayload(ALICE_UID)));
  await assertFails(panelRef.update({
    userId: BOB_UID,
    updatedAt: new Date(Date.now() - 1000),
  }));

  await assertFails(panelRef.collection("components").doc("bad_component").set(
    panelComponentPayload(ALICE_UID, { widthMm: 0 })
  ));
  await assertFails(panelRef.collection("connections").doc("bad_connection").set(
    panelConnectionPayload(ALICE_UID, { conductorColor: "orange" })
  ));
  await assertFails(panelRef.collection("connections").doc("bad_section").set(
    panelConnectionPayload(ALICE_UID, { conductorSectionMm2: 0 })
  ));
});
