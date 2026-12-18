// Authenticated backup encryption (AES-256-GCM + PBKDF2-SHA256) for nightly-export and restore workflows.
// Wire format: "SNENC1" (6 B) || salt (16 B) || iv (12 B) || authTag (16 B) || ciphertext (N B).
// The 34-byte header (magic || salt || iv) is authenticated as AAD so any tampering fails decryption.
import { createCipheriv, createDecipheriv, pbkdf2Sync, randomBytes } from 'node:crypto';

export const MAGIC = Buffer.from('SNENC1', 'ascii');
const SALT_BYTES = 16;
const IV_BYTES = 12;
const TAG_BYTES = 16;
const KEY_BYTES = 32;
export const PBKDF2_ITERATIONS = 600_000;

export function isAuthenticatedArchive(data: Buffer): boolean {
  return data.length >= MAGIC.length + SALT_BYTES + IV_BYTES + TAG_BYTES && data.subarray(0, MAGIC.length).equals(MAGIC);
}

export function encryptBuffer(plaintext: Buffer, passphrase: string, iterations = PBKDF2_ITERATIONS): Buffer {
  if (!passphrase) throw new Error('Passphrase must not be empty');
  const salt = randomBytes(SALT_BYTES);
  const iv = randomBytes(IV_BYTES);
  const key = pbkdf2Sync(passphrase, salt, iterations, KEY_BYTES, 'sha256');
  const header = Buffer.concat([MAGIC, salt, iv]);
  const cipher = createCipheriv('aes-256-gcm', key, iv);
  cipher.setAAD(header);
  const ciphertext = Buffer.concat([cipher.update(plaintext), cipher.final()]);
  const tag = cipher.getAuthTag();
  return Buffer.concat([header, tag, ciphertext]);
}

export function decryptBuffer(archive: Buffer, passphrase: string, iterations = PBKDF2_ITERATIONS): Buffer {
  if (!passphrase) throw new Error('Passphrase must not be empty');
  const headerLen = MAGIC.length + SALT_BYTES + IV_BYTES;
  if (archive.length < headerLen + TAG_BYTES || !archive.subarray(0, MAGIC.length).equals(MAGIC)) {
    throw new Error('Not a valid SNENC1 authenticated archive');
  }
  const salt = archive.subarray(MAGIC.length, MAGIC.length + SALT_BYTES);
  const iv = archive.subarray(MAGIC.length + SALT_BYTES, headerLen);
  const tag = archive.subarray(headerLen, headerLen + TAG_BYTES);
  const ciphertext = archive.subarray(headerLen + TAG_BYTES);
  const header = archive.subarray(0, headerLen);
  const key = pbkdf2Sync(passphrase, salt, iterations, KEY_BYTES, 'sha256');
  const decipher = createDecipheriv('aes-256-gcm', key, iv);
  decipher.setAAD(header);
  decipher.setAuthTag(tag);
  return Buffer.concat([decipher.update(ciphertext), decipher.final()]);
}
