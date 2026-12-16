// Pure client-side QR code encoder (ISO/IEC 18004, Versions 1–5, ECC Level L, Byte mode).
// Used for Household invite links (zero external service, zero runtime dependencies).

export type QrMatrix = {
  size: number;
  /** Row-major boolean grid (`true` = dark module). */
  modules: boolean[];
};

type VersionSpec = {
  version: number;
  size: number;
  dataCodewords: number;
  eccCodewords: number;
  align: number[];
};

const VERSIONS: readonly VersionSpec[] = [
  { version: 1, size: 21, dataCodewords: 19, eccCodewords: 7, align: [] },
  { version: 2, size: 25, dataCodewords: 34, eccCodewords: 10, align: [6, 18] },
  { version: 3, size: 29, dataCodewords: 55, eccCodewords: 15, align: [6, 22] },
  { version: 4, size: 33, dataCodewords: 80, eccCodewords: 20, align: [6, 26] },
  { version: 5, size: 37, dataCodewords: 108, eccCodewords: 26, align: [6, 30] },
];

// GF(256) with primitive polynomial 0x11d.
const GF_EXP = new Uint8Array(512);
const GF_LOG = new Uint8Array(256);
{
  let x = 1;
  for (let i = 0; i < 255; i++) {
    GF_EXP[i] = x;
    GF_LOG[x] = i;
    x <<= 1;
    if (x & 0x100) x ^= 0x11d;
  }
  for (let i = 255; i < 512; i++) GF_EXP[i] = GF_EXP[i - 255]!;
}

function gfMul(a: number, b: number): number {
  return a === 0 || b === 0 ? 0 : GF_EXP[GF_LOG[a]! + GF_LOG[b]!]!;
}

function rsGenerator(degree: number): Uint8Array {
  let poly = new Uint8Array([1]);
  for (let i = 0; i < degree; i++) {
    const next = new Uint8Array(poly.length + 1);
    const factor = GF_EXP[i]!;
    for (let j = 0; j < poly.length; j++) {
      next[j] = next[j]! ^ poly[j]!;
      next[j + 1] = next[j + 1]! ^ gfMul(poly[j]!, factor);
    }
    poly = next;
  }
  return poly;
}

function rsRemainder(data: Uint8Array, eccLen: number): Uint8Array {
  const gen = rsGenerator(eccLen);
  const rem = new Uint8Array(eccLen);
  for (const byte of data) {
    const factor = byte ^ rem[0]!;
    for (let i = 0; i < eccLen - 1; i++) rem[i] = rem[i + 1]!;
    rem[eccLen - 1] = 0;
    for (let i = 0; i < eccLen; i++) rem[i] = rem[i]! ^ gfMul(gen[i + 1]!, factor);
  }
  return rem;
}

function formatBits(mask: number): number {
  // ECC Level L = 01
  const data = (0b01 << 3) | mask;
  let rem = data << 10;
  for (let i = 14; i >= 10; i--) {
    if ((rem >> i) & 1) rem ^= 0x537 << (i - 10);
  }
  return ((data << 10) | rem) ^ 0x5412;
}

function maskBit(mask: number, r: number, c: number): boolean {
  switch (mask) {
    case 0:
      return (r + c) % 2 === 0;
    case 1:
      return r % 2 === 0;
    case 2:
      return c % 3 === 0;
    case 3:
      return (r + c) % 3 === 0;
    case 4:
      return (Math.floor(r / 2) + Math.floor(c / 3)) % 2 === 0;
    case 5:
      return ((r * c) % 2) + ((r * c) % 3) === 0;
    case 6:
      return (((r * c) % 2) + ((r * c) % 3)) % 2 === 0;
    default:
      return (((r + c) % 2) + ((r * c) % 3)) % 2 === 0;
  }
}

function penalty(modules: boolean[], size: number): number {
  let score = 0;
  const at = (r: number, c: number) => modules[r * size + c]!;
  for (let r = 0; r < size; r++) {
    let run = 1;
    for (let c = 1; c < size; c++) {
      if (at(r, c) === at(r, c - 1)) {
        run++;
        if (run === 5) score += 3;
        else if (run > 5) score += 1;
      } else run = 1;
    }
  }
  for (let c = 0; c < size; c++) {
    let run = 1;
    for (let r = 1; r < size; r++) {
      if (at(r, c) === at(r - 1, c)) {
        run++;
        if (run === 5) score += 3;
        else if (run > 5) score += 1;
      } else run = 1;
    }
  }
  for (let r = 0; r < size - 1; r++) {
    for (let c = 0; c < size - 1; c++) {
      const v = at(r, c);
      if (v === at(r, c + 1) && v === at(r + 1, c) && v === at(r + 1, c + 1)) score += 3;
    }
  }
  let dark = 0;
  for (const m of modules) if (m) dark++;
  const pct = (dark * 100) / (size * size);
  score += Math.floor(Math.abs(pct - 50) / 5) * 10;
  return score;
}

/** Encodes UTF-8 [text] (up to 106 bytes) into a QR matrix (Versions 1–5, ECC Level L). */
export function encodeQr(text: string): QrMatrix {
  const bytes = new TextEncoder().encode(text);
  // 4-bit mode + 8-bit length = 12 bits + 4-bit terminator -> byte overhead = 2 bytes.
  const spec = VERSIONS.find((v) => bytes.length + 2 <= v.dataCodewords);
  if (!spec) throw new Error(`QR text too long (${bytes.length} bytes)`);

  // Build data bitstream: mode 0100, 8-bit count, bytes, terminator, byte pad, 0xEC/0x11 pad.
  const bits: number[] = [];
  const pushBits = (val: number, len: number) => {
    for (let i = len - 1; i >= 0; i--) bits.push((val >> i) & 1);
  };
  pushBits(0b0100, 4);
  pushBits(bytes.length, 8);
  for (const b of bytes) pushBits(b, 8);
  const capBits = spec.dataCodewords * 8;
  for (let i = 0; i < 4 && bits.length < capBits; i++) bits.push(0);
  while (bits.length % 8 !== 0) bits.push(0);
  const data = new Uint8Array(spec.dataCodewords);
  for (let i = 0; i < bits.length / 8; i++) {
    let byte = 0;
    for (let j = 0; j < 8; j++) byte = (byte << 1) | bits[i * 8 + j]!;
    data[i] = byte;
  }
  for (let i = bits.length / 8, p = 0; i < spec.dataCodewords; i++, p++) {
    data[i] = p % 2 === 0 ? 0xec : 0x11;
  }

  const ecc = rsRemainder(data, spec.eccCodewords);
  const codewords = new Uint8Array(data.length + ecc.length);
  codewords.set(data, 0);
  codewords.set(ecc, data.length);

  const size = spec.size;
  const func = new Array<boolean>(size * size).fill(false);
  const base = new Array<boolean>(size * size).fill(false);
  const setFn = (r: number, c: number, dark: boolean) => {
    if (r < 0 || c < 0 || r >= size || c >= size) return;
    func[r * size + c] = true;
    base[r * size + c] = dark;
  };

  // Finder patterns + separators.
  const drawFinder = (r0: number, c0: number) => {
    for (let dr = -1; dr <= 7; dr++) {
      for (let dc = -1; dc <= 7; dc++) {
        const r = r0 + dr;
        const c = c0 + dc;
        const inOuter = dr >= 0 && dr <= 6 && dc >= 0 && dc <= 6;
        const dark =
          inOuter && (dr === 0 || dr === 6 || dc === 0 || dc === 6 || (dr >= 2 && dr <= 4 && dc >= 2 && dc <= 4));
        setFn(r, c, dark);
      }
    }
  };
  drawFinder(0, 0);
  drawFinder(0, size - 7);
  drawFinder(size - 7, 0);

  // Alignment patterns (skipping finder overlaps).
  for (const ar of spec.align) {
    for (const ac of spec.align) {
      if ((ar === 6 && ac === 6) || (ar === 6 && ac === size - 7) || (ar === size - 7 && ac === 6)) continue;
      for (let dr = -2; dr <= 2; dr++) {
        for (let dc = -2; dc <= 2; dc++) {
          const dark = Math.max(Math.abs(dr), Math.abs(dc)) !== 1;
          setFn(ar + dr, ac + dc, dark);
        }
      }
    }
  }

  // Timing patterns & dark module.
  for (let i = 8; i < size - 8; i++) {
    setFn(6, i, i % 2 === 0);
    setFn(i, 6, i % 2 === 0);
  }
  setFn(size - 8, 8, true);

  // Reserve format info strips.
  for (let i = 0; i < 9; i++) {
    if (i !== 6) {
      func[8 * size + i] = true;
      func[i * size + 8] = true;
    }
  }
  for (let i = 0; i < 8; i++) {
    func[8 * size + (size - 1 - i)] = true;
    func[(size - 1 - i) * size + 8] = true;
  }

  // Place data + ECC bits in standard upward/downward two-column zigzag.
  let bitIdx = 0;
  const totalBits = codewords.length * 8;
  for (let right = size - 1; right >= 1; right -= 2) {
    if (right === 6) right = 5;
    const upward = ((right + 1) & 2) === 0;
    for (let step = 0; step < size; step++) {
      const r = upward ? size - 1 - step : step;
      for (let dx = 0; dx < 2; dx++) {
        const c = right - dx;
        if (func[r * size + c]) continue;
        const bit = bitIdx < totalBits ? ((codewords[bitIdx >> 3]! >> (7 - (bitIdx & 7))) & 1) === 1 : false;
        bitIdx++;
        base[r * size + c] = bit;
      }
    }
  }

  // Try all 8 masks and pick the lowest penalty.
  let bestModules = base;
  let bestScore = Infinity;
  for (let m = 0; m < 8; m++) {
    const candidate = base.slice();
    for (let r = 0; r < size; r++) {
      for (let c = 0; c < size; c++) {
        if (!func[r * size + c] && maskBit(m, r, c)) {
          candidate[r * size + c] = !candidate[r * size + c];
        }
      }
    }
    const fmt = formatBits(m);
    const setFmt = (r: number, c: number, i: number) => {
      candidate[r * size + c] = ((fmt >> i) & 1) === 1;
    };
    // Around top-left finder (bits 0..14 from LSB to MSB).
    for (let i = 0; i <= 5; i++) setFmt(8, i, 14 - i);
    setFmt(8, 7, 8);
    setFmt(8, 8, 7);
    setFmt(7, 8, 6);
    for (let i = 0; i <= 5; i++) setFmt(5 - i, 8, 5 - i);
    // Split along bottom-left and top-right.
    for (let i = 0; i <= 6; i++) setFmt(size - 1 - i, 8, 14 - i);
    for (let i = 0; i <= 7; i++) setFmt(8, size - 8 + i, 7 - i);

    const score = penalty(candidate, size);
    if (score < bestScore) {
      bestScore = score;
      bestModules = candidate;
    }
  }

  return { size, modules: bestModules };
}
