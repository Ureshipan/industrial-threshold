package dev.industrialthreshold.entity;

import static dev.industrialthreshold.entity.EncounterMonster.Move.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class EncounterMoveTest {
    @Test void committedDirectionalStrikesCanBeSidestepped() {
        for (var move : new EncounterMonster.Move[]{RAKE,THREAD,HAMMER,TALONS,SWOOP}) {
            assertTrue(move.reaches(move.reach,1,true,0));
            assertFalse(move.reaches(move.reach+.01,1,true,0));
            assertFalse(move.reaches(2,0,true,0));
        }
    }
    @Test void pulseCanBeJumpedOrOutranged() {
        assertTrue(GROUND.reaches(4,-1,true,0));
        assertFalse(GROUND.reaches(4,-1,false,.3));
        assertFalse(GROUND.reaches(2,1,true,1.3));
        assertFalse(GROUND.reaches(5.1,1,true,0));
    }
}
