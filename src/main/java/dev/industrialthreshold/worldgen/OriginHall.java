package dev.industrialthreshold.worldgen;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Continuous maintenance aisles through the window courts and their surrounding galleries. */
final class OriginHall {
    static final int ROOF=92;
    static Block material(int worldX,int worldZ,int variant,int layout,int y,WarehousePalette palette,
                          boolean gantry,boolean instruments) {
        int x=worldX & 63, z=worldZ & 63;
        if (y==65 && (worldZ==3 && (worldX==4 || worldX==12) || worldX==4 && worldZ==11))
            return dev.industrialthreshold.core.IndustrialThreshold.CONSOLE.get();
        if (y<64) return palette.floor();
        if (y==64) {
            if (worldX==12 && worldZ==4 || worldX==4 && worldZ==12) return Blocks.OCHRE_FROGLIGHT;
            if ((x==8 || x==24) && (z&15)==8) return palette.lamp();
            if (worldX==4 && worldZ==4) return Blocks.COPPER_BULB;
            if ((x==4 || z==4) && (x+z)%8<3) return Blocks.CUT_COPPER;
            return palette.floor();
        }
        if ((worldX>>6)==0 && (worldZ>>6)==0) layout=1;
        if (layout>=3) { int swap=x; x=z; z=swap; }
        int east=switch(layout) { case 0 -> 21; case 2,4 -> 43; default -> 29; };
        int south=layout==4?19:29;
        boolean court=x>=2 && x<=east && z>=2 && z<=south;
        boolean facade=(x==1 || x==east+1) && z<=south+1 || (z==1 || z==south+1) && x<=east+1;
        int roof=court || facade?ROOF:77+variant;
        if (y>roof) return Blocks.AIR;
        if (y==roof) return (x%8==4 && z%8==4) ? palette.lamp() : palette.ceiling();
        if (facade && y>=70) {
            if ((y-70)%5==0) return Blocks.SMOOTH_QUARTZ;
            return (x+z)%5>1 ? ((x+z+y/5)%7<2 ? palette.lamp() : Blocks.TINTED_GLASS) : palette.wall();
        }
        if (gantry && court && (x==14 || x==15) && z>=10 && z<=23 && (y==76 || y==85)) return Blocks.CUT_COPPER;
        if (gantry && !court && x>=40 && x<=44 && z>=40 && z<=51 && y==65+(z-40)/2)
            return Blocks.POLISHED_TUFF;
        if (gantry && !court && x>=40 && x<=50 && z>=52 && z<=54 && y==71) return Blocks.POLISHED_TUFF;
        if (!court && y>=77 && ((x&31)==0 || (z&31)==0)) return palette.ceiling();
        boolean pier=(x%16==10 || x%16==11) && (z%16==10 || z%16==11);
        boolean gallery=(x==0 || z==0) && (x==0?z:x)%16>=8;
        if (pier || gallery) {
            if (y==69 || y==72) return ((x+z+variant)&3)==0 ? palette.lamp() : Blocks.TINTED_GLASS;
            return palette.wall();
        }
        if (!court && y>=roof-3 && (x%16==10 || z%16==10) && (variant>1 || y>=74)) return palette.wall();
        if (instruments && y==65 && (x==22 || x==23) && z>=14 && z<18+variant*2) return Blocks.CHISELED_COPPER;
        return Blocks.AIR;
    }
}
