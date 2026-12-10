class JRandom:
    M=(1<<48)-1
    def __init__(s,seed): s.seed=(seed ^ 0x5DEECE66D) & s.M
    def next(s,bits):
        s.seed=(s.seed*0x5DEECE66D+0xB) & s.M
        r=s.seed>>(48-bits)
        if r>=1<<(bits-1): r-=1<<bits
        return r
    def nextInt(s,n=None):
        if n is None: return s.next(32)
        if n<=0: raise ValueError
        if n&(-n)==n: return (n*(s.next(31)&0x7fffffff))>>31
        while True:
            bits=s.next(31)&0x7fffffff; val=bits%n
            if bits-val+(n-1) < (1<<31): return val
    def nextBoolean(s): return s.next(1)!=0
def jlong(v):
    v&=(1<<64)-1
    return v-(1<<64) if v>=1<<63 else v
