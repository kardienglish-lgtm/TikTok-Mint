import struct, zipfile, sys, re

def uleb(b, p):
    r = s = 0
    while True:
        x = b[p]; p += 1
        r |= (x & 0x7f) << s; s += 7
        if not x & 0x80: return r, p

def read_dex(data):
    u32 = lambda o: struct.unpack_from('<I', data, o)[0]
    n = u32(0x38); soff = u32(0x3C)
    strings = []
    for i in range(n):
        off = u32(soff + 4*i)
        ln, p = uleb(data, off)
        end = data.index(b'\x00', p)
        strings.append(data[p:end].decode('utf-8', 'replace'))
    tn = u32(0x40); toff = u32(0x44)
    types = [strings[u32(toff+4*i)] for i in range(tn)]
    pn = u32(0x48); poff = u32(0x4C)
    protos = []
    for i in range(pn):
        base = poff + 12*i
        ret = u32(base+4); parv = u32(base+8)
        params = []
        if parv:
            cnt = u32(parv)
            params = [types[struct.unpack_from('<H', data, parv+4+2*j)[0]] for j in range(cnt)]
        protos.append((types[ret], params))
    mn = u32(0x58); moff = u32(0x5C)
    methods = []
    for i in range(mn):
        base = moff + 8*i
        cls = types[struct.unpack_from('<H', data, base)[0]]
        pr = struct.unpack_from('<H', data, base+2)[0]
        name = strings[u32(base+4)]
        ret, params = protos[pr]
        methods.append((cls, name, ret, params))
    return methods

if __name__ == '__main__':
    apk, want = sys.argv[1], sys.argv[2]
    pat = re.compile(want)
    z = zipfile.ZipFile(apk)
    total = 0
    for name in sorted(z.namelist()):
        if not (name.startswith('classes') and name.endswith('.dex')): continue
        for cls, m, ret, params in read_dex(z.read(name)):
            if pat.search(m) or any(pat.search(p) for p in params):
                total += 1
                if total <= 40:
                    print(name, cls, m, '(' + ', '.join(p.lstrip('L').rstrip(';').split('/')[-1] for p in params) + ')', '->', ret.split('/')[-1])
    print('matches:', total)
