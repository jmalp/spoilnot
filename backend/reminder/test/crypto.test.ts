import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { decryptBuffer, encryptBuffer, isAuthenticatedArchive } from '../src/crypto.ts';

// Use a smaller iteration count in unit tests to stay fast while exercising the full AES-256-GCM + PBKDF2 pipeline.
const TEST_ITER = 1_000;

describe('authenticated backup encryption (AES-256-GCM)', () => {
  it('round-trips arbitrary binary data with fresh random salt and iv', () => {
    const plain = Buffer.from('{"household":"h1","products":[1,2,3]}', 'utf8');
    const a = encryptBuffer(plain, 'secret-pass', TEST_ITER);
    const b = encryptBuffer(plain, 'secret-pass', TEST_ITER);
    assert.equal(isAuthenticatedArchive(a), true);
    assert.equal(a.equals(b), false, 'fresh salt and IV must produce distinct ciphertexts');
    assert.deepEqual(decryptBuffer(a, 'secret-pass', TEST_ITER), plain);
    assert.deepEqual(decryptBuffer(b, 'secret-pass', TEST_ITER), plain);
  });

  it('rejects wrong passphrase and any 1-bit tamper in header, tag, or ciphertext', () => {
    const plain = Buffer.from('important pantry export', 'utf8');
    const enc = encryptBuffer(plain, 'right-key', TEST_ITER);
    assert.throws(() => decryptBuffer(enc, 'wrong-key', TEST_ITER));

    const tamperedBody = Buffer.from(enc);
    tamperedBody[tamperedBody.length - 1] ^= 0x01;
    assert.throws(() => decryptBuffer(tamperedBody, 'right-key', TEST_ITER));

    const tamperedSalt = Buffer.from(enc);
    tamperedSalt[8] ^= 0x80;
    assert.throws(() => decryptBuffer(tamperedSalt, 'right-key', TEST_ITER));
  });

  it('distinguishes legacy OpenSSL Salted__ archives from SNENC1 archives', () => {
    const legacy = Buffer.from('Salted__12345678ciphertext-from-openssl-cbc-mode-backup-archive');
    assert.equal(isAuthenticatedArchive(legacy), false);
    assert.throws(() => decryptBuffer(legacy, 'key', TEST_ITER));
  });
});
