import struct, zipfile, sys
from dexmeth import read_dex, uleb
from insns import decode
def _scan_body(data,code,midx,tgt,ms,name,out):
    u32=lambda o: struct.unpack_from('<I',data,o)[0]
    insns=u32(code+12); base=code+16
    for (kk,op,w,mi) in decode(data,base,insns):
        if mi is not None and mi in tgt:
            c,m,_,_=ms[midx]
            out.append((name,c,m,mi))

def callers(apk, targets_fn):
    z=zipfile.ZipFile(apk); out=[]
    for name in sorted(z.namelist()):
        if not (name.startswith('classes') and name.endswith('.dex')): continue
        data=z.read(name)
        ms=read_dex(data)
        tgt={i for i,(c,m,r,p) in enumerate(ms) if targets_fn(c,m,r,p)}
        if not tgt: continue
        u32=lambda o: struct.unpack_from('<I',data,o)[0]
        cdef=u32(0x64); csz=u32(0x60)
        for i in range(csz):
            b=cdef+32*i; doff=u32(b+24)
            if not doff: continue
            p=doff
            sf,p=uleb(data,p); inf,p=uleb(data,p); dm,p=uleb(data,p); vm,p=uleb(data,p)
            for _ in range(sf+inf): _,p=uleb(data,p); _,p=uleb(data,p)
            midx=0
            for n_list in (dm, vm):
                midx=0  # each list (direct, then virtual) accumulates its own method index
                for _ in range(n_list):
                    d,p=uleb(data,p); _,p=uleb(data,p); code,p=uleb(data,p)
                    midx+=d
                    if not code: continue
                    _scan_body(data,code,midx,tgt,ms,name,out)
                continue
            for _ in range(0):
                if not code: continue
                insns=u32(code+12); base=code+16
                for (kk,op,w,mi) in decode(data,base,insns):
                    if mi is not None and mi in tgt:
                        c,m,_,_=ms[midx]
                        out.append((name, c, m, mi))
    return out
if __name__=='__main__':
    apk=sys.argv[1]
    date=callers(apk, lambda c,m,r,p: c=='Lcom/ss/android/ugc/aweme/feed/model/Aweme;' and m=='getCreateTime')
    print('== callers of Aweme.getCreateTime:', len(date))
    for x in sorted(set(date))[:25]: print('  ', x[0], x[1], x[2])
    stk=callers(apk, lambda c,m,r,p: r=='V' and len(p)>=4 and 'Landroid/view/View;' in p and p[-1].endswith('StickerTemplate;'))
    print('== callers of the four StickerTemplate click handlers:', len(stk))
    for x in sorted(set(stk))[:25]: print('  ', x[0], x[1], x[2])
