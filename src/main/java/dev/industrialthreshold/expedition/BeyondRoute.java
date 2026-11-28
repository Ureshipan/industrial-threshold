package dev.industrialthreshold.expedition;

import java.util.SplittableRandom;
import java.util.UUID;

/** A keyed permutation visits every cell in the chart before reusing geography. */
public record BeyondRoute(int x,int z,int dx,int dz,int task) {
    static final long MASK=(1L<<36)-1;
    public static BeyondRoute at(long seed,UUID explorer,long ordinal) {
        var key=new SplittableRandom(seed ^ explorer.getMostSignificantBits() ^ Long.rotateLeft(explorer.getLeastSignificantBits(),23));
        long cell=(key.nextLong()+(key.nextLong()|1)*ordinal)&MASK;
        var random=new SplittableRandom(cell ^ seed ^ Long.rotateLeft(ordinal,11));
        int x=((int)(cell&0x3ffff)-131072)*64+4;
        int z=((int)(cell>>>18)-131072)*64+4;
        // Keep the central control room and its refuge free of contract arrivals.
        if (Math.abs(x)<128 && Math.abs(z)<128) x+=16_777_216;
        return new BeyondRoute(x,z,32+32*random.nextInt(3),32*random.nextInt(-2,3),
                (int)((ordinal+key.nextInt(4))&3));
    }
}
