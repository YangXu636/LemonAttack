package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

/** Stateless keys. Feature streams never advance another object's generator. */
record SilkSeed(long root) {
    static long mix(long x) {
        x=(x^(x>>>30))*0xbf58476d1ce4e5b9L;
        x=(x^(x>>>27))*0x94d049bb133111ebL;
        return x^(x>>>31);
    }

    long at(int x,int z) {
        return mix(root ^ mix(((long)x<<32) ^ (z&0xffffffffL)));
    }

    static long point(double x,double z) {
        return mix(Double.doubleToLongBits(x)^Long.rotateLeft(mix(Double.doubleToLongBits(z)),29));
    }

    long edge(double x,double z,double u,double v) {
        long a=point(x,z),b=point(u,v);
        return mix(root ^ Math.min(a,b) ^ Long.rotateLeft(Math.max(a,b),17));
    }

    // Shuffle a deck per 2x2 neighbourhood. Every 3x3 search includes
    // one complete deck, so /silkfold always has a nearby jump candidate.
    SilkJunction.Kind junction(int i,int j) {
        long bits=mix(at(i>>1,j>>1)^0x216689dd97L);
        int slot=(i&1)+2*(j&1);
        for (int k=4;k>1;k--) {
            int swap=(int)Long.remainderUnsigned(bits,k);
            if (slot==k-1) slot=swap;
            else if (slot==swap) slot=k-1;
            bits=mix(bits+0x19e733);
        }
        return SilkJunction.Kind.values()[slot];
    }
}
