/**
 * Minimal OSC 1.0 encoder for ArkTS (no external deps).
 * Message = address (NUL-terminated, padded to 4-byte multiple)
 *         + type-tag string (padded) + arguments.
 */
export class Osc {
  static pad4(s: string): Uint8Array {
    const size: number = ((s.length + 4) >> 2) << 2; // ceil((len+1)/4)*4
    const out = new Uint8Array(size);
    for (let i = 0; i < s.length; i++) {
      out[i] = s.charCodeAt(i) & 0x7f;
    }
    return out;
  }

  private static head(addr: string, tags: string): Uint8Array {
    const a = Osc.pad4(addr);
    const t = Osc.pad4(',' + tags);
    const out = new Uint8Array(a.length + t.length);
    out.set(a, 0);
    out.set(t, a.length);
    return out;
  }

  static int(addr: string, v: number): Uint8Array {
    const h = Osc.head(addr, 'i');
    const out = new Uint8Array(h.length + 4);
    out.set(h, 0);
    const dv = new DataView(out.buffer);
    dv.setInt32(h.length, v);
    return out;
  }

  static float(addr: string, v: number): Uint8Array {
    const h = Osc.head(addr, 'f');
    const out = new Uint8Array(h.length + 4);
    out.set(h, 0);
    const dv = new DataView(out.buffer);
    dv.setFloat32(h.length, v);
    return out;
  }

  /** true -> ",T" (no arg), false -> ",F" (no arg) */
  static bool(addr: string, v: boolean): Uint8Array {
    return Osc.head(addr, v ? 'T' : 'F');
  }
}