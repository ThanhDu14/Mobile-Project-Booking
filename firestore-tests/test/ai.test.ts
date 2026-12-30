import { afterAll, beforeAll, it } from 'vitest';
import { assertFails, type RulesTestEnvironment } from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, setDoc, updateDoc } from 'firebase/firestore';
import { createTestEnv, seedCurrentAdmin } from './setup';
import { seedUser } from './fixtures';

let env: RulesTestEnvironment;
const usage = 'users/alice/aiUsage/20261005';
const cache = 'aiSearchCache/test';
const metrics = 'aiMetrics/test';
beforeAll(async () => {
  env = await createTestEnv();
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async ctx => {
    for (const uid of ['alice', 'bob']) await ctx.firestore().doc('users/' + uid).set(seedUser(uid));
    for (const path of [usage, cache, metrics]) await ctx.firestore().doc(path).set({count: 10});
  });
  await seedCurrentAdmin(env, 'admin');
}, 60000);
afterAll(async () => { await env?.cleanup(); });

// USAGE is served by the authenticated Edge Function. Raw counters are private even to self.
function ref(actor: string, path: string) {
  const ctx = actor === 'guest' ? env.unauthenticatedContext()
    : env.authenticatedContext(actor, {appRole: actor === 'admin' ? 'ADMIN' : 'PLAYER'});
  return doc(ctx.firestore(), path);
}
for (const [index, actor] of ['alice', 'bob', 'guest'].entries()) {
  it('AI-' + (index + 1) + ' denies raw reads by ' + actor, async () => {
    await assertFails(getDoc(ref(actor, usage)));
  });
}
it('AI-4 cannot reset or create quota', async () => {
  await assertFails(updateDoc(ref('alice', usage), {count: 0}));
  await assertFails(setDoc(ref('alice', usage + '1'), {count: 0}));
  await assertFails(deleteDoc(ref('alice', usage)));
});
for (const [index, path] of [cache, metrics].entries()) {
  it('AI-' + (index + 5) + ' restricts ' + path, async () => {
    for (const actor of ['guest', 'alice']) {
      await assertFails(getDoc(ref(actor, path)));
      await assertFails(setDoc(ref(actor, path), {count: 0}));
    }
  });
}
it('AI-7 admin client cannot read service records', async () => {
  for (const path of [usage,metrics,cache]) await assertFails(getDoc(ref('admin', path)));
});
it('AI-8 admin cannot tamper with records', async () => {
  for (const path of [usage,metrics,cache]) await assertFails(deleteDoc(ref('admin', path)));
});
