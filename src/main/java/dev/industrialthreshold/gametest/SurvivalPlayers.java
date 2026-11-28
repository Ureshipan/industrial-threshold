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
        return join(test, UUID.randomUUID());
    }

    static ServerPlayer join(GameTestHelper test, UUID uuid) {
        var players = test.getLevel().getServer().getPlayerList();
        var profile = new GameProfile(uuid, "Explorer" + uuid.toString().substring(0, 8));
        var cookie = new CommonListenerCookie(profile, 0, net.minecraft.server.level.ClientInformation.createDefault(), false,
                net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        var player = players.getPlayerForLogin(profile, cookie.clientInformation());
        players.placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        test.assertTrue(!player.isCreative() && !player.isSpectator() && !player.getAbilities().instabuild, "survival fixture has privileged abilities");
        return player;
    }
}
