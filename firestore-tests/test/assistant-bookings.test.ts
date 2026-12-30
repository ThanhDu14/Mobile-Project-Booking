import { afterAll, beforeAll, describe, expect, it } from 'vitest';
import { assertFails, type RulesTestEnvironment } from '@firebase/rules-unit-testing';
import { collection, doc, documentId, limit, orderBy, startAfter, writeBatch, getDoc, getDocs, query, setDoc, Timestamp, updateDoc, where } from 'firebase/firestore';
import { createTestEnv, seedCurrentAdmin } from './setup';

// 023/T046. Privileged roles retain their normal rules. The player-mode query itself must be UID scoped.
describe('DuBai player-mode booking history', () => {
  let env: RulesTestEnvironment;
  const from = Date.parse('2026-12-14T00:00:00+07:00');
  const until = from + 7 * 86400000;

  beforeAll(async () => {
    env = await createTestEnv();
    await env.clearFirestore();
    await seedCurrentAdmin(env, 'admin');
    await env.withSecurityRulesDisabled(async ctx => {
      const db = ctx.firestore();
      await setDoc(doc(db, 'users/owner'), { role: 'OWNER', ownerStatus: 'APPROVED', accountStatus: 'ACTIVE' });
      await setDoc(doc(db, 'venues/demo'), { ownerId: 'owner' });
      for (const uid of ['a', 'b', 'owner', 'admin']) {
        for (const [suffix, time] of Object.entries({ before: from - 1, first: from, last: until - 1, after: until })) {
          await setDoc(doc(db, 'bookings', uid + '-' + suffix), {
            userId: uid, venueId: 'demo', status: 'PENDING', startAt: Timestamp.fromMillis(time),
          });
        }
      }
    });
  });

  afterAll(async () => { await env.cleanup(); });

  it('player A cannot read, query or confirm a booking for B', async () => {
    const db = env.authenticatedContext('a', { appRole: 'PLAYER' }).firestore();
    const ref = doc(db, 'bookings/b-first');
    await assertFails(getDoc(ref));
    await assertFails(updateDoc(ref, { status: 'CONFIRMED' }));
    await assertFails(getDocs(query(collection(db, 'bookings'), where('userId', '==', 'b'),
      where('startAt', '>=', Timestamp.fromMillis(from)), where('startAt', '<', Timestamp.fromMillis(until)))));
  });

  it('resumes at the document ID for equal start times, without filtering status', async () => {
    await env.withSecurityRulesDisabled(async ctx => {
      const db = ctx.firestore();
      const batch = writeBatch(db);
      for (let i = 0; i < 101; i++) {
        batch.set(doc(db, 'bookings', 'range-' + String(i).padStart(3, '0')), {
          userId: 'range', venueId: 'demo', status: i % 2 ? 'CONFIRMED' : 'CANCELLED',
          startAt: Timestamp.fromMillis(from),
        });
      }
      await batch.commit();
    });
    const db = env.authenticatedContext('range', { appRole: 'PLAYER' }).firestore();
    const base = query(collection(db, 'bookings'), where('userId', '==', 'range'),
      where('startAt', '>=', Timestamp.fromMillis(from)), where('startAt', '<', Timestamp.fromMillis(until)),
      orderBy('startAt'), orderBy(documentId()));
    const ids: string[] = [];
    for (const size of [50, 50, 1]) {
      const page = await getDocs(query(base, ...(ids.length ? [startAfter(Timestamp.fromMillis(from), ids.at(-1))] : []), limit(51)));
      const shown = page.docs.slice(0, 50);
      expect(shown).toHaveLength(size);
      ids.push(...shown.map(row => row.id));
    }
    expect(new Set(ids).size).toBe(101);
  });

  for (const [uid, appRole] of [['a', 'PLAYER'], ['owner', 'OWNER'], ['admin', 'ADMIN']]) {
    it(appRole + ' using the player filter gets only their own rows in [from, until)', async () => {
      const db = env.authenticatedContext(uid, { appRole }).firestore();
      const rows = await getDocs(query(collection(db, 'bookings'), where('userId', '==', uid),
        where('startAt', '>=', Timestamp.fromMillis(from)), where('startAt', '<', Timestamp.fromMillis(until))));
      expect(rows.docs.map(row => row.id).sort()).toEqual([uid + '-first', uid + '-last']);
    });
  }
});
