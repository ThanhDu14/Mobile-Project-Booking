import { afterAll, beforeAll, expect, it } from 'vitest';
import { assertFails, type RulesTestEnvironment } from '@firebase/rules-unit-testing';
import { collection, doc, getDoc, getDocs, query, setDoc, updateDoc, where, orderBy, startAt, endAt } from 'firebase/firestore';
import { createTestEnv } from './setup';

let env: RulesTestEnvironment;
const guest = () => env.unauthenticatedContext().firestore();
const player = () => env.authenticatedContext('player', { appRole: 'PLAYER' }).firestore();
beforeAll(async () => {
  env = await createTestEnv();
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async ctx => {
    const db = ctx.firestore();
    for (const id of ['a', 'b', 'hidden']) {
      await setDoc(doc(db, 'venues', id), {
        ownerId: 'other', status: id === 'hidden' ? 'HIDDEN' : 'ACTIVE', districtId: 'q10',
        geohash: 'w3gv' + id, ratingAvg: id === 'b' ? 5 : 4, ratingCount: 10,
      });
    }
  });
});
afterAll(async () => { await env.cleanup(); });

for (const [label, client] of [['M-1 guest', guest], ['M-2 player', player]] as const) {
  it(label + ' sees only active venues', async () => {
    const snap = await getDocs(query(collection(client(), 'venues'), where('status', '==', 'ACTIVE'),
      orderBy('geohash'), startAt('w3gv'), endAt('w3gv~')));
    expect(snap.docs.map(d => d.id)).toEqual(['a', 'b']);
  });
}
it('M-3 range without status denied', async () => {
  await assertFails(getDocs(query(collection(guest(), 'venues'), orderBy('geohash'), startAt('w3gv'), endAt('w3gv~'))));
});
it('M-4 hidden venue denied', async () => {
  await assertFails(getDoc(doc(guest(), 'venues/hidden')));
});
it('M-5 guest district results ordered by rating', async () => {
  const snap = await getDocs(query(collection(guest(), 'venues'), where('status', '==', 'ACTIVE'),
    where('districtId', '==', 'q10'), orderBy('ratingAvg', 'desc'), orderBy('ratingCount', 'desc')));
  expect(snap.docs.map(d => d.id)).toEqual(['b', 'a']);
});
it('M-6 player cannot move a venue', async () => {
  const ref = doc(player(), 'venues/a');
  await assertFails(updateDoc(ref, { geohash: 'other' }));
  await assertFails(setDoc(ref, { geohash: 'other' }));
});
