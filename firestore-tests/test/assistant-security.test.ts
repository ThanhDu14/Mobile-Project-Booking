import { afterAll, beforeAll, beforeEach, describe, it } from 'vitest';
import { assertFails, type RulesTestEnvironment } from '@firebase/rules-unit-testing';
import { doc, getDoc, setDoc, updateDoc } from 'firebase/firestore';
import { createTestEnv, seedCurrentAdmin } from './setup';
import { seedUser } from './fixtures';

let env: RulesTestEnvironment;
const paths = ['users/alice/assistantUsage/20261205', 'users/alice/assistantControl/current',
  'users/alice/assistantRequests/request1', 'assistantBudgets/20261205', 'assistantRuntime/config'];
beforeAll(async () => { env = await createTestEnv(); }, 60_000);
beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async ctx => {
    await setDoc(doc(ctx.firestore(), 'users/alice'), seedUser('alice'));
    await setDoc(doc(ctx.firestore(), 'users/bob'), seedUser('bob'));
    for (const path of paths) await setDoc(doc(ctx.firestore(), path), { usedTurns: 20, enabled: false });
  });
  await seedCurrentAdmin(env, 'admin');
});
afterAll(async () => { await env?.cleanup(); });
describe('023 assistant service-owned data', () => {
  for (const actor of ['guest', 'alice', 'bob', 'admin']) {
    it(`${actor} cannot read or change counters, ledger, global budget or enable AI`, async () => {
      const db = actor === 'guest' ? env.unauthenticatedContext().firestore()
        : env.authenticatedContext(actor, { appRole: actor === 'admin' ? 'ADMIN' : 'PLAYER' }).firestore();
      for (const path of paths) {
        await assertFails(getDoc(doc(db, path)));
        await assertFails(updateDoc(doc(db, path), { usedTurns: 0, enabled: true }));
      }
      await assertFails(setDoc(doc(db, 'users/alice/assistantRequests/new'), { state: 'SETTLED' }));
    });
  }
});
