const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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

test("Unauthenticated user cannot read or write any user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("measurements").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("measurements")
      .doc("m_1")
      .set({
        userId: ALICE_UID,
        title: "Plot A",
        mode: "IMAGE",
        preferredUnitId: "shotok",
        totalAreaSqMeters: 40.468564224,
        totalPerimeterMeters: 26.0,
        layers: [],
        createdAt: past,
        updatedAt: past,
      })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("custom_units").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("preferences").get()
  );
});

test("Authenticated owner can create, update, list, and delete measurements", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const measRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("measurements")
    .doc("meas_1");

  await assertSucceeds(
    measRef.set({
      userId: ALICE_UID,
      title: "Joyra Dag 104",
      mode: "IMAGE",
      preferredUnitId: "shotok",
      totalAreaSqMeters: 121.405,
      totalPerimeterMeters: 45.2,
      calibrationPxPerFoot: 4.5,
      mapId: "joyra_67",
      layers: [
        {
          id: "layer_1",
          name: "Layer 1",
          colorHex: "#4F46E5",
          areaSqMeters: 121.405,
          perimeterMeters: 45.2,
          points: [
            { a: 100.0, b: 100.0 },
            { a: 200.0, b: 100.0 },
            { a: 200.0, b: 200.0 },
          ],
        },
      ],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("measurements").get()
  );

  await assertSucceeds(
    measRef.update({
      title: "Joyra Dag 104 Revised",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    measRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("measurements")
      .doc("meas_2")
      .set({
        id: "meas_2",
        userId: ALICE_UID,
        title: "Bad ID Field",
        mode: "MAP",
        preferredUnitId: "shotok",
        totalAreaSqMeters: 10,
        totalPerimeterMeters: 10,
        layers: [],
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(measRef.delete());
});

test("Cross-user isolation blocks Bob from Alice data across all subcollections", async () => {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("measurements")
      .doc("m1")
      .set({
        userId: ALICE_UID,
        title: "Private Plot",
        mode: "MAP",
        preferredUnitId: "shotok",
        totalAreaSqMeters: 100,
        totalPerimeterMeters: 40,
        layers: [],
        createdAt: past,
        updatedAt: past,
      });
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("custom_units")
      .doc("u1")
      .set({
        userId: ALICE_UID,
        name: "Bigha Local",
        symbol: "bl",
        sqMetersFactor: 1400.0,
        createdAt: past,
        updatedAt: past,
      });
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("preferences")
      .doc("settings")
      .set({
        userId: ALICE_UID,
        preferredUnitId: "shotok",
        labelColorName: "WHITE",
        mapType: "SATELLITE",
        createdAt: past,
        updatedAt: past,
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("measurements")
      .doc("m1")
      .get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("measurements").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("custom_units").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("preferences")
      .doc("settings")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("custom_units")
      .doc("u2")
      .set({
        userId: BOB_UID,
        name: "Injected",
        symbol: "inj",
        sqMetersFactor: 10,
        createdAt: past,
        updatedAt: past,
      })
  );
});

test("Custom units, user maps, and preferences enforce schema bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("custom_units")
      .doc("unit_1")
      .set({
        userId: ALICE_UID,
        name: "Local Gonda",
        symbol: "gonda",
        sqMetersFactor: 86.4,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Invalid factor <= 0 fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("custom_units")
      .doc("unit_bad")
      .set({
        userId: ALICE_UID,
        name: "Zero",
        symbol: "z",
        sqMetersFactor: 0,
        createdAt: past,
        updatedAt: past,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("user_maps")
      .doc("map_1")
      .set({
        userId: ALICE_UID,
        name: "Plot Blueprint",
        widthPx: 1200,
        heightPx: 900,
        calibrationPxPerFoot: 3.25,
        createdAt: past,
        updatedAt: past,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("preferences")
      .doc("settings")
      .set({
        userId: ALICE_UID,
        preferredUnitId: "katha",
        labelColorName: "YELLOW",
        mapType: "SATELLITE",
        createdAt: past,
        updatedAt: past,
      })
  );

  // Tampered future timestamp fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("preferences")
      .doc("settings_future")
      .set({
        userId: ALICE_UID,
        preferredUnitId: "shotok",
        labelColorName: "WHITE",
        mapType: "STANDARD",
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );
});
