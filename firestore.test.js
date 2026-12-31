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
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any persistent desk collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("deskState").doc("paper_main").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("deskState").doc("paper_diag").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("openPositions").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("shadowDecisions").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("runtimeEvents").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("ledgerEntries").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("strategies").get());
});

test("Owner can initialize isolated $2,000 paper_main and $250 paper_diag ledgers; LIVE_ARMED and cross-user access fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("deskState").doc("paper_main").set({
      userId: ALICE_UID,
      systemStatus: "RUNNING",
      equityUsd: 2000.0,
      peakEquityUsd: 2000.0,
      freeCashUsd: 2000.0,
      reservedCashUsd: 0.0,
      inventoryUnits: 0.0,
      dailyRealizedPnlUsd: 0.0,
      consecutiveLosses: 0,
      openPositionsCount: 0,
      activeSymbol: "BTC/USD",
      executionMode: "PAPER",
      totalSimulatedTrades: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("deskState").doc("paper_diag").set({
      userId: ALICE_UID,
      systemStatus: "PAUSED",
      equityUsd: 250.0,
      peakEquityUsd: 250.0,
      freeCashUsd: 250.0,
      reservedCashUsd: 0.0,
      inventoryUnits: 0.0,
      dailyRealizedPnlUsd: 0.0,
      consecutiveLosses: 0,
      openPositionsCount: 0,
      activeSymbol: "BTC/USD",
      executionMode: "SHADOW",
      totalSimulatedTrades: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // LIVE_ARMED must be rejected at Firestore security rules layer
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("deskState").doc("paper_main").update({
      executionMode: "LIVE_ARMED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Arbitrary doc IDs outside allowed ledgers must fail
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("deskState").doc("live_prod").set({
      userId: ALICE_UID,
      systemStatus: "RUNNING",
      equityUsd: 5000.0,
      peakEquityUsd: 5000.0,
      freeCashUsd: 5000.0,
      reservedCashUsd: 0.0,
      inventoryUnits: 0.0,
      dailyRealizedPnlUsd: 0.0,
      consecutiveLosses: 0,
      openPositionsCount: 0,
      activeSymbol: "BTC/USD",
      executionMode: "PAPER",
      totalSimulatedTrades: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bob.collection("users").doc(ALICE_UID).collection("deskState").doc("paper_main").get());
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("deskState").doc("paper_main").update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Persistent openPositions support ledgerProfile partitioning, updates, and forbid delete or cross-user read", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("openPositions").doc("pos_1").set({
      userId: ALICE_UID,
      positionId: "pos_1",
      ledgerProfile: "MAIN_2000",
      symbol: "BTC/USD",
      strategyId: "MAMBA_5M_V1",
      agentId: "MAMBA",
      status: "OPEN",
      qty: 0.002,
      entryPrice: 91200.0,
      entryFeeUsd: 0.72,
      stopLossPrice: 90400.0,
      takeProfitPrice: 93200.0,
      trailingHighPrice: 91200.0,
      openedAtEpochMs: Date.now() - 60000,
      maxHoldMs: 2700000,
      realizedNetPnlUsd: 0.0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("openPositions").doc("pos_1").update({
      status: "CLOSED",
      stopLossPrice: 90900.0,
      trailingHighPrice: 92000.0,
      closeReason: "PROTECTIVE_STOP",
      realizedNetPnlUsd: 1.45,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bob.collection("users").doc(ALICE_UID).collection("openPositions").doc("pos_1").get());
  await assertFails(alice.collection("users").doc(ALICE_UID).collection("openPositions").doc("pos_1").delete());
});

test("SHADOW decisions and runtimeEvents are strictly append-only and owner-scoped", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("shadowDecisions").doc("dec_1").set({
      userId: ALICE_UID,
      mode: "SHADOW",
      symbol: "BTC/USD",
      intervalKey: "BTC_USD_14_35",
      regime: "TRENDING_UP",
      strategyId: "MAMBA_5M_V1",
      decision: "SIGNAL_ADMITTED",
      reason: "SHADOW recorded signal without placing order",
      spotPrice: 91500.0,
      spreadBps: 1.8,
      midasNetEdgeUsd: 1.24,
      feedSource: "KRAKEN_WS_V2",
      createdAt: ts,
    })
  );

  await assertFails(alice.collection("users").doc(ALICE_UID).collection("shadowDecisions").doc("dec_1").update({ decision: "TAMPERED" }));
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("shadowDecisions").doc("dec_1").get());

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("runtimeEvents").doc("evt_1").set({
      userId: ALICE_UID,
      eventType: "RECONCILE_OK",
      severity: "INFO",
      summary: "Recovered 1 open position; cash+inventory delta $0.0000",
      equityUsd: 2001.25,
      dailyNetPnlUsd: 1.25,
      reconcileDeltaUsd: 0.0,
      createdAt: ts,
    })
  );

  await assertFails(alice.collection("users").doc(ALICE_UID).collection("runtimeEvents").doc("evt_1").delete());
});

test("TruthCore ledgerEntries are append-only", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 2000);
  const hash64 = "a".repeat(64);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("ledgerEntries").doc("entry_1").set({
      userId: ALICE_UID,
      traceId: "trace_1",
      strategyId: "MAMBA_5M_V1",
      agentId: "MAMBA",
      symbol: "BTC/USD",
      side: "BUY",
      qty: 0.005,
      fillPrice: 92400.0,
      feeUsd: 1.84,
      netEdgeExpectedUsd: 2.10,
      realizedNetPnlUsd: 0.0,
      entryHash: hash64,
      prevHash: "GENESIS",
      createdAt: ts,
    })
  );

  await assertFails(alice.collection("users").doc(ALICE_UID).collection("ledgerEntries").doc("entry_1").update({ realizedNetPnlUsd: 9999.0 }));
  await assertFails(alice.collection("users").doc(ALICE_UID).collection("ledgerEntries").doc("entry_1").delete());
});
