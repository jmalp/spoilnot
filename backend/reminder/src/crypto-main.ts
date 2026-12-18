// CLI for authenticated AES-256-GCM encryption/decryption of nightly export archives.
// Usage: node dist/crypto-main.js <encrypt|decrypt|is-gcm> <inFile> [outFile]
import { readFile, writeFile } from 'node:fs/promises';
import { decryptBuffer, encryptBuffer, isAuthenticatedArchive } from './crypto.ts';

async function main(): Promise<void> {
  const [mode, inPath, outPath] = process.argv.slice(2);
  if (!mode || !inPath) {
    console.error('Usage: node dist/crypto-main.js <encrypt|decrypt|is-gcm> <inFile> [outFile]');
    process.exit(2);
  }
  const input = await readFile(inPath);
  if (mode === 'is-gcm') {
    process.exit(isAuthenticatedArchive(input) ? 0 : 1);
  }
  const passphrase = process.env.EXPORT_ENCRYPTION_KEY ?? '';
  if (!passphrase || !outPath) {
    console.error('EXPORT_ENCRYPTION_KEY and outFile are required');
    process.exit(2);
  }
  if (mode === 'encrypt') {
    await writeFile(outPath, encryptBuffer(input, passphrase));
  } else if (mode === 'decrypt') {
    await writeFile(outPath, decryptBuffer(input, passphrase));
  } else {
    console.error(`Unknown mode: ${mode}`);
    process.exit(2);
  }
}

main().catch((err: unknown) => {
  console.error(err instanceof Error ? err.message : 'crypto error');
  process.exit(1);
});
