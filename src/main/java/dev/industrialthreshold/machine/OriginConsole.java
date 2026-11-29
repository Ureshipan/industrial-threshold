package dev.industrialthreshold.machine;

import dev.industrialthreshold.expedition.OriginOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class OriginConsole extends Block {
    public OriginConsole() { super(Properties.of().strength(4).noOcclusion().lightLevel(state -> 6)); }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                        Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer operator && operator.isAlive() && !operator.isSpectator()
                && operator.canInteractWithBlock(pos,0) && level.dimension() == OriginOperation.ORIGIN) {
            var operation = OriginOperation.get(operator.serverLevel());
            Component response = operation.useConsole(operator,pos);
            operator.displayClientMessage(response,true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
