// Deletes the saved pantry notes of every household (docs/RUNBOOK.md, "Delete the saved pantry notes"). Used once.
//   node dist/drop-notes-main.js [--apply]     a dry run, which only counts, without --apply
// Only the field `note` of stock documents, and without a new `updatedAt`: the apps no longer read notes, and a new
// stamp would make every phone download those items again (DESIGN 9.8).
// Workflow logs are public with the repository: it prints counts, never a note or a household ID.
import { FieldPath, FieldValue, getFirestore, type Firestore, type QueryDocumentSnapshot } from 'firebase-admin/firestore';
import { householdIds } from './backup.ts';
import { bulkWrites } from './bulk.ts';
import { fromEnv, NO_CREDENTIAL, signedIn } from './credentials.ts';
import { JobError, runMain } from './errors.ts';

const PAGE = 400;

/** A household's items that have a note, a page at a time. Ordering by a field leaves out documents without it. */
async function* notedItems(db: Firestore, householdId: string): AsyncGenerator<QueryDocumentSnapshot[]> {
  const query = db.collection(`households/${householdId}/stock`)
    .orderBy('note').orderBy(FieldPath.documentId()).select('note').limit(PAGE);
  let page = (await query.get()).docs;
  while (page.length > 0) {
    yield page;
    page = (await query.startAfter(page[page.length - 1]).get()).docs;
  }
}

async function main(): Promise<void> {
  const args = process.argv.slice(2);
  if (args.some((a) => a !== '--apply')) {
    console.log('Usage: drop-notes-main.js [--apply]');
    throw new JobError('usage', 'Unknown arguments');
  }
  const apply = args.includes('--apply');
  const credentials = fromEnv('drop-notes');
  if (!credentials) throw new JobError('no-key', NO_CREDENTIAL);
  console.log(signedIn(credentials));
  const db = getFirestore(credentials.app);
  const households = await householdIds(db);
  let items = 0;
  let withNotes = 0;
  let failed = 0;
  for (const id of households) {
    const before = items;
    for await (const page of notedItems(db, id)) {
      items += page.length;
      if (!apply) continue;
      const writes = bulkWrites(db);
      for (const item of page) writes.update(item.ref, { note: FieldValue.delete() });
      failed += await writes.close();
    }
    if (items > before) withNotes++;
  }
  console.log(`project ${credentials.projectId}: ${items} pantry item(s) with a note, in ${withNotes} of ${households.length} household(s)`);
  if (!apply) {
    console.log('[dry run] Nothing written. Run again with --apply to delete these notes for good.');
    return;
  }
  console.log(`removed ${items - failed} note(s), ${failed} failed`);
  if (failed > 0) {
    console.error('Run it again: it removes only the notes that are left.');
    process.exitCode = 1;
  }
}

runMain('drop-notes', main);
