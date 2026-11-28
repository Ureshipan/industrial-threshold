package dev.industrialthreshold.expedition;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OriginCycleTest {
    @Test void outagesAndBothSwitchesGateVictory() {
        var cycle=new OriginCycle(799,0,0);
        cycle.advance(true);
        for (int i=0;i<300;i++) cycle.advance(true);
        assertEquals(800,cycle.ticks());
        assertTrue(cycle.reroute());assertFalse(cycle.reroute());
        for (int i=0;i<101;i++) cycle.advance(false);
        assertEquals(799,cycle.ticks());
        for (int i=0;i<900;i++) cycle.advance(true);
        assertEquals(1600,cycle.ticks());
        assertTrue(cycle.reroute());
        for (int i=0;i<900;i++) cycle.advance(true);
        assertEquals(2400,cycle.ticks());
    }
    @Test void routesAreReproducibleDistinctAndBounded() {
        UUID id=new UUID(77,91);
        var visited=new HashSet<String>();
        var tasks=new HashSet<Integer>();
        for (int i=0;i<10000;i++) {
            var r=BeyondRoute.at(1234,id,i);
            assertEquals(r,BeyondRoute.at(1234,id,i));
            assertTrue(Math.abs(r.x())<29_000_000 && Math.abs(r.z())<29_000_000);
            assertTrue(visited.add(r.x()+","+r.z()));
            tasks.add(r.task());
            if (i%4==3) { assertEquals(4,tasks.size());tasks.clear(); }
        }
    }
}
