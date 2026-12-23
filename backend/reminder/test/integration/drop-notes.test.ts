// Deleting the saved pantry notes against the Firestore emulator (redesign R15), run as the workflow runs it.
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { generateKeyPairSync } from 'node:crypto';
import { after, before, beforeEach, it } from 'node:test';
import { fileURLToPath } from 'node:url';
import { deleteApp, initializeApp, type App } from 'firebase-admin/app';
import { getFirestore, Timestamp, type Firestore } from 'firebase-admin/firestore';

const PROJECT = 'demo-drop-notes-test';
const host = process.env.FIRESTORE_EMULATOR_HOST;
// Shaped like a Firestore auto-ID, which the public log must not show.
const HOUSEHOLD = 'Hh7Q2xLmR9tVb4KcW1zN';
const SECRET = 'behind the oat milk';
const stamp = Timestamp.fromDate(new Date('2026-10-01T08:00:00.000Z'));

const { privateKey } = generateKeyPairSync('rsa', {
  modulusLength: 2048,
  privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
  publicKeyEncoding: { type: 'spki', format: 'pem' },
});
const keyFile = JSON.stringify({
  type: 'service_account', project_id: PROJECT, private_key: privateKey,
  client_email: `throwaway@${PROJECT}.iam.gserviceaccount.com`,
});

const main = fileURLToPath(new URL('../../src/drop-notes-main.ts', import.meta.url));
function run(args: string[] = [], env: Record<string, string> = { FIREBASE_SERVICE_ACCOUNT_JSON: keyFile }) {
  const { status, stdout, stderr } = spawnSync(process.execPath, [main, ...args], {
    encoding: 'utf8',
    env: { PATH: process.env.PATH, FIRESTORE_EMULATOR_HOST: host, ...env },
  });
  const out = stdout + stderr;
  assert.equal(out.includes(SECRET), false, "a note's text");
  assert.equal(out.includes(HOUSEHOLD), false, 'a full household ID');
  assert.equal(out.includes('PRIVATE KEY'), false, 'the key');
  return { status, out };
}

let app: App;
let db: Firestore;

before(() => {
  assert.ok(host, 'Run inside the Firestore emulator (FIRESTORE_EMULATOR_HOST)');
  app = initializeApp({ projectId: PROJECT }, 'drop-notes-test');
  db = getFirestore(app);
});

after(async () => {
  await deleteApp(app);
});

const item = { productId: 'p1', quantity: 2, expiryDate: '2026-10-20', updatedAt: stamp, updatedBy: 'u1' };

/** Everything stored, by path. */
async function everything(): Promise<Record<string, unknown>> {
  const all: Record<string, unknown> = {};
  for (const group of ['households', 'stock', 'items', 'recipes', 'meals']) {
    for (const d of (await db.collectionGroup(group).get()).docs) all[d.ref.path] = d.data();
  }
  return all;
}

beforeEach(async () => {
  await fetch(`http://${host}/emulator/v1/projects/${PROJECT}/databases/(default)/documents`, { method: 'DELETE' });
  const b = db.batch();
  const home = `households/${HOUSEHOLD}`;
  b.set(db.doc(home), { name: 'Home', ownerUid: 'u1' });
  b.set(db.doc(`${home}/stock/noted`), { ...item, note: SECRET });
  b.set(db.doc(`${home}/stock/empty`), { ...item, note: null });
  b.set(db.doc(`${home}/stock/plain`), item);
  b.set(db.doc(`${home}/stock/gone`), { ...item, deletedAt: stamp });
  b.set(db.doc(`${home}/stock/gone-noted`), { ...item, note: SECRET, deletedAt: stamp });
  b.set(db.doc(`${home}/groceryLists/g1/items/i1`), { name: 'Eggs', note: SECRET });
  b.set(db.doc(`${home}/recipes/r1`), { title: 'Pie', note: SECRET });
  b.set(db.doc(`${home}/meals/m1`), { title: 'Pie', note: SECRET });
  b.set(db.doc('households/h2'), { name: 'Other', ownerUid: 'u2' });
  b.set(db.doc('households/h2/stock/s1'), { ...item, note: SECRET });
  b.set(db.doc('households/h3'), { name: 'No notes', ownerUid: 'u3' });
  await b.commit();
});

it('a dry run counts and writes nothing', async () => {
  const stored = await everything();
  const { status, out } = run();
  assert.equal(status, 0, out);
  assert.match(out, /4 pantry item\(s\) with a note, in 2 of 3 household\(s\)/);
  assert.match(out, /\[dry run\] Nothing written/);
  assert.deepEqual(await everything(), stored);
});

it('--apply removes only the pantry notes, without a new update stamp, and a second run finds none', async () => {
  const expected = await everything();
  for (const [path, data] of Object.entries(expected)) if (path.includes('/stock/')) delete (data as { note?: unknown }).note;
  const { status, out } = run(['--apply']);
  assert.equal(status, 0, out);
  assert.match(out, /removed 4 note\(s\), 0 failed/);
  assert.deepEqual(await everything(), expected);
  assert.match(run().out, /0 pantry item\(s\) with a note, in 0 of 3 household\(s\)/);
});

it('goes past one page of items', async () => {
  const writer = db.bulkWriter();
  for (let i = 0; i < 850; i++) void writer.set(db.doc(`households/h2/stock/many${i}`), { ...item, note: 'same' });
  await writer.close();
  assert.match(run(['--apply']).out, /removed 854 note\(s\), 0 failed/);
  assert.match(run().out, /0 pantry item\(s\) with a note/);
});

it('refuses an unknown argument, a missing credential and another project, and writes nothing', async () => {
  const stored = await everything();
  for (const [args, env, code] of [
    [['--aply'], undefined, 'usage'],
    [['--apply'], {}, 'no-key'],
    [['--apply'], { FIREBASE_SERVICE_ACCOUNT_JSON: keyFile, EXPECTED_PROJECT: 'spoilnot-prod' }, 'wrong-project'],
  ] as const) {
    const { status, out } = run([...args], env);
    assert.equal(status, 1, out);
    assert.match(out, new RegExp(`drop-notes failed: ${code}\\.`));
  }
  assert.deepEqual(await everything(), stored);
});
