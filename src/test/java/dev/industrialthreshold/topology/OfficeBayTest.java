package dev.industrialthreshold.topology;

import java.util.ArrayDeque;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OfficeBayTest {
    @Test void everyBayHasOpenPerimeterAndAllFreeCellsAreReachable() {
        for (int index = -256; index <= 256; index++) {
            int x=index*16,z=-index*16;
            var sector=new SectorPlan(175001, x>>6, z>>6);
            for (int variant=0; variant<OfficeBay.LAYOUT_COUNT; variant++)
                checkConnected(OfficeBay.layout(sector,x,z,RoomWeights.DEFAULT,variant),x,z);
        }
    }

    private static void checkConnected(OfficeBay bay, int x, int z) {
        var queue=new ArrayDeque<Integer>();
        var seen=new boolean[256];
        queue.add(0);
        seen[0]=true;
        int count=0,open=0;
        while (!queue.isEmpty()) {
            int cell=queue.removeFirst(); count++;
            int u=cell%16,v=cell/16;
            for (int[] dir:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) {
                int a=u+dir[0],b=v+dir[1];
                if (a<0 || a>=16 || b<0 || b>=16 || seen[b*16+a] || bay.solid(x+a,z+b)) continue;
                seen[b*16+a]=true; queue.addLast(b*16+a);
            }
        }
        for(int i=0;i<256;i++) if (!bay.solid(x+i%16,z+i/16)) open++;
        assertTrue(open>=230);
        assertEquals(open,count);
        assertFalse(bay.solid(x+4,z+4));
    }
}
