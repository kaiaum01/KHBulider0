const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid";
const BOB = "bob_uid";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => { if (testEnv) await testEnv.cleanup(); });
beforeEach(async () => { if (testEnv) await testEnv.clearFirestore(); });

test("Unauthenticated denied across workspace collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE).collection("works").get());
  await assertFails(unauth.collection("users").doc(ALICE).collection("proposals").doc("p1").set({
    userId: ALICE,
    title: "Blocked",
    status: "rascunho",
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  }));
});

test("Owner can CRUD work, proposal, installment, agenda, visitReport, room3d, deliveryChecklist", async () => {
  const db = testEnv.authenticatedContext(ALICE).firestore();
  const past = new Date(Date.now() - 5000);
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(db.collection("users").doc(ALICE).collection("works").doc("w_1").set({
    userId: ALICE,
    name: "Obra Jardim Europa",
    clientName: "Mariana",
    budget: 150000,
    tasks: [],
    logs: [],
    costs: [],
    createdAt: past,
    updatedAt: past,
  }));
  await assertSucceeds(db.collection("users").doc(ALICE).collection("works").doc("w_1").update({
    budget: 165000,
    updatedAt: now,
  }));
  await assertSucceeds(db.collection("users").doc(ALICE).collection("works").get());

  await assertSucceeds(db.collection("users").doc(ALICE).collection("proposals").doc("prop_1").set({
    userId: ALICE,
    title: "Projeto Arquitetônico",
    status: "rascunho",
    bdiPercent: 20,
    validityDays: 15,
    totalAmount: 18500,
    items: [],
    createdAt: past,
    updatedAt: past,
  }));

  await assertSucceeds(db.collection("users").doc(ALICE).collection("installments").doc("inst_1").set({
    userId: ALICE,
    title: "Parcela 1/3",
    amount: 4500,
    status: "pendente",
    dueDate: "2026-12-30",
    createdAt: past,
    updatedAt: past,
  }));

  await assertSucceeds(db.collection("users").doc(ALICE).collection("agendaEvents").doc("ev_1").set({
    userId: ALICE,
    title: "Vistoria técnica",
    kind: "visita",
    date: "2026-12-28",
    done: false,
    createdAt: past,
    updatedAt: past,
  }));

  await assertSucceeds(db.collection("users").doc(ALICE).collection("visitReports").doc("vr_1").set({
    userId: ALICE,
    title: "Vistoria Residência A",
    visitDate: "2026-12-24",
    findings: [],
    createdAt: past,
    updatedAt: past,
  }));

  await assertSucceeds(db.collection("users").doc(ALICE).collection("rooms3d").doc("r_1").set({
    userId: ALICE,
    name: "Sala de Estar",
    widthM: 5.0,
    depthM: 4.5,
    createdAt: past,
    updatedAt: past,
  }));

  await assertSucceeds(db.collection("users").doc(ALICE).collection("deliveryChecklist").doc("d_1").set({
    userId: ALICE,
    label: "ART assinada e emitida",
    done: false,
    createdAt: past,
    updatedAt: past,
  }));
});

test("Cross-user access, extra ghost fields, bad status, and future timestamps fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("works").doc("w_a").set({
    userId: ALICE, name: "Privada", createdAt: past, updatedAt: past,
  }));

  // Cross-user read & write blocked
  await assertFails(bobDb.collection("users").doc(ALICE).collection("works").doc("w_a").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("works").doc("w_a").update({ name: "Hack", updatedAt: past }));

  // Ghost field blocked
  await assertFails(aliceDb.collection("users").doc(ALICE).collection("works").doc("w_ghost").set({
    userId: ALICE, name: "Ghost", isAdmin: true, createdAt: past, updatedAt: past,
  }));

  // Invalid proposal status blocked
  await assertFails(aliceDb.collection("users").doc(ALICE).collection("proposals").doc("p_bad").set({
    userId: ALICE, title: "Bad", status: "hacked", createdAt: past, updatedAt: past,
  }));

  // Future timestamp blocked
  await assertFails(aliceDb.collection("users").doc(ALICE).collection("installments").doc("i_future").set({
    userId: ALICE, title: "Future", amount: 100, status: "pendente",
    createdAt: new Date(Date.now() + 60000), updatedAt: new Date(Date.now() + 60000),
  }));
});
