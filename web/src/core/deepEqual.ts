/**
 * Fast structural equality for plain data snapshots (Firestore models, arrays, Dates, primitives).
 * Replaces JSON.stringify comparison in repository observables without allocating large strings.
 */
export function deepEqual<T>(a: T, b: T): boolean {
  if (Object.is(a, b)) return true;
  if (a === null || b === null || typeof a !== 'object' || typeof b !== 'object') return false;
  if (a instanceof Date || b instanceof Date) {
    return a instanceof Date && b instanceof Date && a.getTime() === b.getTime();
  }
  if (Array.isArray(a) || Array.isArray(b)) {
    if (!Array.isArray(a) || !Array.isArray(b) || a.length !== b.length) return false;
    for (let i = 0; i < a.length; i++) {
      if (!deepEqual(a[i], b[i])) return false;
    }
    return true;
  }
  const objA = a as Record<string, unknown>;
  const objB = b as Record<string, unknown>;
  const keysA = Object.keys(objA);
  const keysB = Object.keys(objB);
  let countA = 0;
  for (const k of keysA) {
    if (objA[k] !== undefined) countA++;
  }
  let countB = 0;
  for (const k of keysB) {
    if (objB[k] !== undefined) countB++;
  }
  if (countA !== countB) return false;
  for (const k of keysA) {
    const va = objA[k];
    if (va === undefined) continue;
    if (!(k in objB) || !deepEqual(va, objB[k])) return false;
  }
  return true;
}
