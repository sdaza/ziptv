import sys

def pmt_streams(path):
    data = open(path, "rb").read()
    pmt_pid = None
    for off in range(0, len(data) - 188, 188):
        p = data[off:off + 188]
        if p[0] != 0x47 or not (p[1] & 0x40):
            continue
        pid = ((p[1] & 0x1F) << 8) | p[2]
        afc = (p[3] >> 4) & 3
        i = 4 + (1 + p[4] if afc in (2, 3) else 0)
        sec = p[i + 1 + p[i]:]
        if pid == 0 and pmt_pid is None:
            n = ((sec[1] & 0x0F) << 8) | sec[2]
            for j in range(8, 3 + n - 4, 4):
                if (sec[j] << 8 | sec[j + 1]) != 0:
                    pmt_pid = ((sec[j + 2] & 0x1F) << 8) | sec[j + 3]
        elif pid == pmt_pid:
            n = ((sec[1] & 0x0F) << 8) | sec[2]
            pil = ((sec[10] & 0x0F) << 8) | sec[11]
            j, end, out = 12 + pil, 3 + n - 4, []
            while j < end:
                st, epid = sec[j], ((sec[j + 1] & 0x1F) << 8) | sec[j + 2]
                el = ((sec[j + 3] & 0x0F) << 8) | sec[j + 4]
                d, k, tags = sec[j + 5:j + 5 + el], 0, []
                while k < len(d):
                    tags.append("0x%02X" % d[k])
                    k += 2 + d[k + 1]
                out.append("pid 0x%X stream_type 0x%02X descriptors [%s]" % (epid, st, " ".join(tags)))
                j += 5 + el
            return out
    return ["no PMT found"]

for f in sys.argv[1:]:
    print(f, "->", "; ".join(pmt_streams(f)))
