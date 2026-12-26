// Cơ sở mới duyệt ở trạng thái SETUP: ẩn với người chơi, chủ sân chỉ mở được khi đủ sân,
// bảng giá và tài khoản nhận tiền; không được quay lại SETUP.
import { afterAll, beforeAll, beforeEach, describe, it } from 'vitest';
import { assertFails, assertSucceeds, type RulesTestEnvironment } from '@firebase/rules-unit-testing';
import { collection, doc, getDoc, getDocs, query, setDoc, updateDoc, where } from 'firebase/firestore';
import { createTestEnv } from './setup';

let env: RulesTestEnvironment;

const player = () => env.authenticatedContext('player1', { appRole: 'PLAYER' }).firestore();
const ownerA = () => env.authenticatedContext('owner-a', { appRole: 'OWNER' }).firestore();

const payoutAccount = {
  bankBin: '970422',
  bankShortName: 'MBBank',
  accountNumber: '0123456789',
  accountHolderName: 'NGUYEN VAN A',
};

async function seedVenue(id: string, data: Record<string, unknown>) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), `venues/${id}`), { ownerId: 'owner-a', name: id, ...data });
  });
}

beforeAll(async () => {
  env = await createTestEnv();
});

beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'users/owner-a'), { role: 'OWNER', ownerStatus: 'APPROVED', accountStatus: 'ACTIVE' });
    await setDoc(doc(ctx.firestore(), 'users/player1'), { role: 'PLAYER', accountStatus: 'ACTIVE' });
  });
});

afterAll(async () => {
  await env.cleanup();
});

describe('venue SETUP: ẩn với người chơi', () => {
  it('người chơi không đọc được cơ sở đang thiết lập, chủ sân thì đọc được', async () => {
    await seedVenue('v-setup', { status: 'SETUP', courtCount: 0, minPricePerHour: 0 });
    await assertFails(getDoc(doc(player(), 'venues/v-setup')));
    await assertSucceeds(getDoc(doc(ownerA(), 'venues/v-setup')));
  });

  it('truy vấn trang chủ (status == ACTIVE) không trả về cơ sở SETUP', async () => {
    await seedVenue('v-setup', { status: 'SETUP' });
    await seedVenue('v-live', { status: 'ACTIVE' });
    const snap = await assertSucceeds(getDocs(query(collection(player(), 'venues'), where('status', '==', 'ACTIVE'))));
    if (snap.docs.map((d) => d.id).join() !== 'v-live') throw new Error('unexpected venues');
  });
});

describe('venue SETUP → ACTIVE', () => {
  it('mở được khi đủ sân, bảng giá và tài khoản nhận tiền', async () => {
    await seedVenue('v-ready', { status: 'SETUP', courtCount: 2, minPricePerHour: 100000, payoutAccount });
    await assertSucceeds(updateDoc(doc(ownerA(), 'venues/v-ready'), { status: 'ACTIVE' }));
  });

  it('không mở được khi chưa có sân', async () => {
    await seedVenue('v1', { status: 'SETUP', courtCount: 0, minPricePerHour: 100000, payoutAccount });
    await assertFails(updateDoc(doc(ownerA(), 'venues/v1'), { status: 'ACTIVE' }));
  });

  it('không mở được khi chưa có bảng giá', async () => {
    await seedVenue('v2', { status: 'SETUP', courtCount: 2, minPricePerHour: 0, payoutAccount });
    await assertFails(updateDoc(doc(ownerA(), 'venues/v2'), { status: 'ACTIVE' }));
  });

  it('không mở được khi chưa có tài khoản nhận tiền', async () => {
    await seedVenue('v3', { status: 'SETUP', courtCount: 2, minPricePerHour: 100000 });
    await assertFails(updateDoc(doc(ownerA(), 'venues/v3'), { status: 'ACTIVE' }));
  });

  it('khai 3 sân trong hồ sơ: mới tạo 2 sân thì chưa mở được, đủ 3 sân thì mở được', async () => {
    await seedVenue('v-decl', { status: 'SETUP', declaredCourtCount: 3, courtCount: 2, minPricePerHour: 100000, payoutAccount });
    await assertFails(updateDoc(doc(ownerA(), 'venues/v-decl'), { status: 'ACTIVE' }));
    await env.withSecurityRulesDisabled(async (ctx) => {
      await updateDoc(doc(ctx.firestore(), 'venues/v-decl'), { courtCount: 3 });
    });
    await assertSucceeds(updateDoc(doc(ownerA(), 'venues/v-decl'), { status: 'ACTIVE' }));
  });

  it('chủ sân không tự hạ số sân đã khai để lách', async () => {
    await seedVenue('v-decl2', { status: 'SETUP', declaredCourtCount: 3, courtCount: 1, minPricePerHour: 100000, payoutAccount });
    await assertFails(updateDoc(doc(ownerA(), 'venues/v-decl2'), { declaredCourtCount: 1 }));
    await assertFails(updateDoc(doc(ownerA(), 'venues/v-decl2'), { status: 'ACTIVE', declaredCourtCount: 1 }));
  });

  it('thêm tài khoản và mở cùng lúc cũng được', async () => {
    await seedVenue('v4', { status: 'SETUP', courtCount: 1, minPricePerHour: 80000 });
    await assertSucceeds(updateDoc(doc(ownerA(), 'venues/v4'), { status: 'ACTIVE', payoutAccount }));
  });

  it('không chuyển thẳng SETUP → HIDDEN, và không tự sửa courtCount để lách', async () => {
    await seedVenue('v5', { status: 'SETUP', courtCount: 0, minPricePerHour: 0, payoutAccount });
    await assertFails(updateDoc(doc(ownerA(), 'venues/v5'), { status: 'HIDDEN' }));
    await assertFails(updateDoc(doc(ownerA(), 'venues/v5'), { status: 'ACTIVE', courtCount: 3, minPricePerHour: 100000 }));
  });

  it('chủ sân vẫn sửa thông tin và thêm tài khoản khi đang SETUP', async () => {
    await seedVenue('v6', { status: 'SETUP', courtCount: 0, minPricePerHour: 0 });
    await assertSucceeds(updateDoc(doc(ownerA(), 'venues/v6'), { phone: '0901234567', payoutAccount }));
  });
});

describe('cơ sở đã mở không quay lại SETUP', () => {
  it('ACTIVE/HIDDEN không chuyển về SETUP; ACTIVE ↔ HIDDEN vẫn như cũ', async () => {
    await seedVenue('v-live', { status: 'ACTIVE', courtCount: 2, minPricePerHour: 100000 });
    await assertFails(updateDoc(doc(ownerA(), 'venues/v-live'), { status: 'SETUP' }));
    await assertSucceeds(updateDoc(doc(ownerA(), 'venues/v-live'), { status: 'HIDDEN' }));
    await assertSucceeds(updateDoc(doc(ownerA(), 'venues/v-live'), { status: 'ACTIVE' }));
  });
});

it('020 owner keyword writes require a bounded list, without blocking legacy metadata edits', async () => {
  await seedVenue('keyword-test', { status: 'ACTIVE' });
  const ref = doc(ownerA(), 'venues/keyword-test');
  await assertSucceeds(updateDoc(ref, { address: 'Q10' }));
  await assertSucceeds(updateDoc(ref, { name: 'Đông' })); // legacy venue without an index
  await assertFails(updateDoc(ref, { nameKeywords: 'dong' }));
  await assertFails(updateDoc(ref, { nameKeywords: Array(61).fill('xx') }));
  await assertSucceeds(updateDoc(ref, { name: 'Đông', nameKeywords: ['do', 'don', 'dong'] }));
  await assertFails(updateDoc(ref, { nameKeywords: Array(61).fill('xy') }));
});
