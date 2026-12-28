package me.zimzaza4.geyserutils.spigot;

import lombok.Getter;
import me.zimzaza4.geyserutils.common.camera.data.CameraPreset;
import me.zimzaza4.geyserutils.common.channel.GeyserUtilsChannels;
import me.zimzaza4.geyserutils.common.manager.PacketManager;
import me.zimzaza4.geyserutils.common.packet.NpcFormResponseCustomPayloadPacket;
import me.zimzaza4.geyserutils.spigot.api.form.NpcDialogueForm;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.Messenger;
import org.geysermc.floodgate.api.FloodgateApi;

import java.util.UUID;

public final class GeyserUtils extends JavaPlugin {

    private static final int MAX_INCOMING_PACKET_BYTES = 512;

    @Getter
    private static GeyserUtils instance;

    @Getter
    private static PacketManager packetManager;

    private static boolean isBedrockPlayer(Player player) {
        if (!Bukkit.getPluginManager().isPluginEnabled("floodgate")) {
            return false;
        }
        return FloodgateHook.isFloodgatePlayer(player.getUniqueId());
    }

    private static final class FloodgateHook {
        private FloodgateHook() {
        }

        private static boolean isFloodgatePlayer(UUID uuid) {
            return FloodgateApi.getInstance().isFloodgatePlayer(uuid);
        }
    }

    @Override
    public void onEnable() {
        // Plugin startup logic
        instance = this;
        packetManager = new PacketManager();
        Messenger messenger = this.getServer().getMessenger();

        CameraPreset.load();
        messenger.registerOutgoingPluginChannel(this, GeyserUtilsChannels.MAIN);
        messenger.registerIncomingPluginChannel(this, GeyserUtilsChannels.MAIN, (channel, player, message) -> {
            if (!channel.equals(GeyserUtilsChannels.MAIN)) {
                return;
            }
            if (!isBedrockPlayer(player)) {
                return;
            }
            if (!NpcDialogueForm.hasOpenForm(player.getUniqueId())) {
                return;
            }
            if (message == null || message.length == 0 || message.length > MAX_INCOMING_PACKET_BYTES) {
                return;
            }
            NpcFormResponseCustomPayloadPacket response = packetManager.decodeNpcFormResponse(message);
            if (response == null || response.getFormId() == null) {
                return;
            }
            NpcDialogueForm form = NpcDialogueForm.getOwnedForm(response.getFormId(), player.getUniqueId());
            if (form == null) {
                return;
            }

            if (form.handler() != null && response.getButtonId() != -1) {
                form.handler().accept(response.getFormId(), response.getButtonId());
            }
            if (response.getButtonId() == -1) {
                if (form.closeHandler() != null) {
                    form.closeHandler().accept(response.getFormId());
                }
                NpcDialogueForm.removeForm(response.getFormId());
            }
        });
    }

    @Override
    public void onDisable() {
        // Plugin shutdown logic
    }

}
