package dev.industrialthreshold.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;

final class SurvivalPlayers {
    private SurvivalPlayers() {}

    static ServerPlayer join(GameTestHelper test) {
        var players = test.getLevel().getServer().getPlayerList();
        UUID uuid = UUID.randomUUID();
        var profile = new GameProfile(uuid, "Explorer" + uuid.toString().substring(0, 8));
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        var player = players.getPlayerForLogin(profile, cookie.clientInformation());
        players.placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        test.assertTrue(!player.isCreative() && !player.isSpectator() && !player.getAbilities().instabuild, "survival fixture has privileged abilities");
        return player;
    }
}
