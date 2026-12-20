"""Minimaler OSC/UDP-Listener: empfaengt OSC-Pakete auf Port 9000 und loggt sie.

Nur Stdlib. Log: osc_received.log (gleicher Ordner).
Start: py -3.15 osc_listener.py
"""
import socket
import struct
import sys
import time
from pathlib import Path

HOST = "0.0.0.0"
PORT = 9000
LOG = Path(__file__).with_name("osc_received.log")


def cstr(data: bytes, pos: int):
    end = data.index(b"\x00", pos)
    s = data[pos:end].decode("utf-8", "replace")
    return s, pos + len(s) + 1 + ((4 - (len(s) + 1) % 4) % 4)  # auf 4-Byte-Grenze


def parse_osc(data: bytes):
    """Liefert (adresse, [(typ, wert), ...]) oder None."""
    try:
        addr, pos = cstr(data, 0)
        if not data[pos:].startswith(b","):
            return None
        tags, pos = cstr(data, pos)[0], cstr(data, pos)[1]
        vals = []
        for t in tags.lstrip(","):
            if t == "i":
                vals.append(("i", struct.unpack_from(">i", data, pos)[0])); pos += 4
            elif t == "f":
                vals.append(("f", struct.unpack_from(">f", data, pos)[0])); pos += 4
            elif t == "b":
                vals.append(("b", bool(struct.unpack_from(">i", data, pos)[0]))); pos += 4
            elif t == "d":
                vals.append(("d", struct.unpack_from(">d", data, pos)[0])); pos += 8
            elif t == "s":
                s, pos = cstr(data, pos); vals.append(("s", s))
            elif t == "T":
                vals.append(("T", True))
            elif t == "F":
                vals.append(("F", False))
            else:
                vals.append((t, "?"))
        return addr, vals
    except Exception:
        return None


def fmt(vals):
    out = []
    for t, v in vals:
        if t == "f":
            out.append(f"{v:.3f}")
        else:
            out.append(str(v))
    return " ".join(out)


def main():
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    sock.bind((HOST, PORT))
    print(f"OSC-Listener auf {HOST}:{PORT} — warte auf Pakete...", flush=True)
    with LOG.open("a", encoding="utf-8") as log:
        log.write(f"\n=== Listener-Start {time.strftime('%Y-%m-%d %H:%M:%S')} ===\n")
        count = 0
        last_summary = time.time()
        while True:
            data, addr = sock.recvfrom(4096)
            parsed = parse_osc(data)
            now = time.strftime("%H:%M:%S")
            if parsed:
                a, vals = parsed
                line = f"{now} {addr[0]}:{addr[1]} {a} [{fmt(vals)}]"
            else:
                line = f"{now} {addr[0]}:{addr[1]} (unparsiert, {len(data)} Bytes)"
            log.write(line + "\n")
            log.flush()
            print(line, flush=True)
            count += 1
            if time.time() - last_summary > 30:
                log.write(f"--- {count} Pakete seit Start ---\n")
                log.flush()
                last_summary = time.time()
                count = 0


if __name__ == "__main__":
    try:
        main()
    except KeyboardInterrupt:
        sys.exit(0)