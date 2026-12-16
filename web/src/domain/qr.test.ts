import { describe, expect, it } from 'vitest';
import { encodeQr } from './qr';

describe('encodeQr', () => {
  it('encodes short text as Version 1 (21x21) with valid finder and timing patterns', () => {
    const qr = encodeQr('HELLO');
    expect(qr.size).toBe(21);
    expect(qr.modules).toHaveLength(21 * 21);
    const at = (r: number, c: number) => qr.modules[r * qr.size + c];
    // Top-left finder corners and center.
    expect(at(0, 0)).toBe(true);
    expect(at(0, 6)).toBe(true);
    expect(at(6, 0)).toBe(true);
    expect(at(3, 3)).toBe(true);
    expect(at(1, 1)).toBe(false);
    // Separator around top-left finder.
    expect(at(7, 0)).toBe(false);
    expect(at(0, 7)).toBe(false);
    // Dark module at (size - 8, 8).
    expect(at(qr.size - 8, 8)).toBe(true);
    // Timing pattern alternates.
    expect(at(6, 8)).toBe(true);
    expect(at(6, 9)).toBe(false);
    expect(at(6, 10)).toBe(true);
  });

  it('encodes a full Spoil Not invite URL cleanly as Version 3 (29x29)', () => {
    const url = 'https://spoilnot-prod.web.app/?join=ABCDE23456';
    const qr = encodeQr(url);
    expect(qr.size).toBe(29);
    // Alignment pattern center at (22, 22) is dark, ring at distance 1 is light, outer ring at 2 is dark.
    const at = (r: number, c: number) => qr.modules[r * qr.size + c];
    expect(at(22, 22)).toBe(true);
    expect(at(21, 22)).toBe(false);
    expect(at(20, 22)).toBe(true);
  });

  it('is deterministic and rejects payloads above Version 5 capacity', () => {
    const a = encodeQr('https://spoilnot-prod.web.app/?join=ABCDE23456');
    const b = encodeQr('https://spoilnot-prod.web.app/?join=ABCDE23456');
    expect(a).toEqual(b);
    expect(() => encodeQr('x'.repeat(120))).toThrow();
  });
});
