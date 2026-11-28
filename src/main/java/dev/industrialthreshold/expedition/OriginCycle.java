package dev.industrialthreshold.expedition;

/** Paid ticks are retained across short interruptions. Two line changes require an operator. */
public final class OriginCycle {
    public static final int DURATION = 2400;
    private int ticks, switches, outage;

    public OriginCycle(int ticks,int switches,int outage) {
        this.ticks=Math.clamp(ticks,0,DURATION);
        this.switches=Math.clamp(switches,0,2);
        this.outage=Math.clamp(outage,0,100);
    }
    public boolean interference() { return switches<2 && ticks >= (switches+1)*800; }
    public boolean reroute() {
        if (!interference()) return false;
        switches++;
        return true;
    }
    public void advance(boolean paid) {
        if (ticks==DURATION || interference()) return;
        if (paid) { ticks++; outage=0; }
        else if (outage<100) outage++;
        else ticks=Math.max(0,ticks-1);
    }
    public int ticks() { return ticks; }
    public int switches() { return switches; }
    public int outage() { return outage; }
}
