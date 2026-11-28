package dev.industrialthreshold.expedition;

import dev.industrialthreshold.core.IndustrialThreshold;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(IndustrialThreshold.ID)
@PrefixGameTestTemplate(false)
public final class OriginArchiveTests {
    @GameTest(template="bench")
    public static void overlappingPocketsAndUnknownArchives(GameTestHelper test) {
        var registry=test.getLevel().registryAccess();
        var pockets=new FieldPockets();
        var a=new UUID(13,1);
        var b=new UUID(13,2);
        var first=new BlockPos(-16,65,-16);
        var second=first.east(96);
        pockets.claim(a,first);pockets.claim(b,first);
        pockets.claim(a,second);
        pockets=FieldPockets.load(pockets.save(new CompoundTag(),registry),registry);
        test.assertTrue(pockets.home(a).equals(second) && pockets.home(b).equals(first),"owners conflated");
        test.assertTrue(pockets.contains(first.east(11)) && !pockets.contains(first.east(12)),"cross-chunk radius wrong");
        pockets.claim(b,second);
        test.assertFalse(pockets.contains(first),"stale refuge index");
        var future=new CompoundTag();future.putInt("SchemaVersion",90);future.putLong("Keep",89);
        var locked=FieldPockets.load(future,registry);
        test.assertFalse(locked.claim(a,first),"unknown refuge format accepted a write");
        test.assertTrue(future.equals(locked.save(new CompoundTag(),registry))
                && future.equals(OriginOperation.load(future,registry).save(new CompoundTag(),registry)),"original archive lost");
        test.succeed();
    }
}
