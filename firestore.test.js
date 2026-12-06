const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_ferro_123";
const BOB_UID = "bob_ferro_456";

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

test("Unauthenticated user cannot read or write any FerroRuta collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("vehicles").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("deliveries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("inventory").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("veh_1").set({
      userId: ALICE_UID,
      code: "FR-01",
      plate: "ABC-123",
      model: "Isuzu",
      driverName: "Carlos",
      driverPhone: "5512345678",
      vehicleType: "CAMION_3_5T",
      status: "DISPONIBLE",
      capacityKg: 3500,
      currentLoadKg: 0,
      latitude: 19.43,
      longitude: -99.13,
      speedKmh: 0,
      routeProgress: 0,
      currentZone: "Central",
      gpsLiveActive: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: CargoVehicle create, partial telemetry update, and rejection of @DocumentId id field", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("veh_fr01").set({
      userId: ALICE_UID,
      code: "FR-01",
      plate: "GTO-482-B",
      model: "Isuzu ELF 400",
      driverName: "Carlos Mendoza",
      driverPhone: "55 4120 8831",
      vehicleType: "CAMION_3_5T",
      status: "EN_RUTA",
      capacityKg: 3500,
      currentLoadKg: 2800,
      latitude: 19.44,
      longitude: -99.14,
      speedKmh: 45,
      routeProgress: 0.4,
      currentZone: "Corredor Norte",
      gpsLiveActive: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("veh_fr01").update({
      latitude: 19.45,
      longitude: -99.15,
      speedKmh: 52,
      routeProgress: 0.55,
      currentZone: "Corredor Norte",
      gpsLiveActive: true,
      status: "EN_RUTA",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject extra @DocumentId 'id' field in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("veh_bad").set({
      id: "veh_bad",
      userId: ALICE_UID,
      code: "FR-99",
      plate: "BAD-999",
      model: "Test",
      driverName: "Test Driver",
      driverPhone: "",
      vehicleType: "PICKUP",
      status: "DISPONIBLE",
      capacityKg: 1000,
      currentLoadKg: 0,
      latitude: 19.4,
      longitude: -99.1,
      speedKmh: 0,
      routeProgress: 0,
      currentZone: "Central",
      gpsLiveActive: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("veh_fr01").update({
      speedKmh: 60,
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("DeliveryOrder: workflow updates succeed until ENTREGADO terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("deliveries").doc("del_1").set({
      userId: ALICE_UID,
      orderCode: "ENT-1041",
      customerName: "Constructora Vértice",
      customerPhone: "55 8812 3301",
      deliveryAddress: "Av. Tecnológico 412",
      zone: "Corredor Norte",
      itemsSummary: "45 bultos cemento",
      totalWeightKg: 2250.0,
      priority: "OBRA",
      status: "EN_RUTA",
      assignedVehicleId: "veh_fr01",
      assignedVehicleCode: "FR-01",
      etaMinutes: 18,
      stopProgress: 0.65,
      notes: "Portón lateral",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("deliveries").doc("del_1").update({
      status: "ENTREGADO",
      etaMinutes: 0,
      stopProgress: 1.0,
      notes: "Entregado con firma",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: once ENTREGADO, status cannot be reverted
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("deliveries").doc("del_1").update({
      status: "EN_RUTA",
      etaMinutes: 15,
      stopProgress: 0.5,
      notes: "Reabierto",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("InventoryItem & CustomerNotification & LogisticsSettings: cross-user isolation enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("inv_1").set({
      userId: ALICE_UID,
      sku: "FER-CEM-50",
      name: "Cemento Gris 50kg",
      category: "CONSTRUCCION",
      stock: 100,
      minStock: 25,
      unit: "bultos",
      weightKg: 50.0,
      aisleLocation: "Patio A-1",
      unitPrice: 235.0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("inv_1").update({
      stock: 95,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("not_1").set({
      userId: ALICE_UID,
      deliveryId: "del_1",
      orderCode: "ENT-1041",
      customerName: "Constructora Vértice",
      customerPhone: "55 8812 3301",
      channel: "WHATSAPP",
      triggerStatus: "ENTREGADO",
      message: "Pedido entregado",
      delivered: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").set({
      userId: ALICE_UID,
      autoNotifyDispatch: true,
      autoNotifyNearby: true,
      autoNotifyDelivered: true,
      defaultChannel: "WHATSAPP",
      depotName: "Ferretería Central",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("inventory").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("inventory").doc("inv_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").get());
});
