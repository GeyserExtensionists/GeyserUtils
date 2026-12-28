package me.zimzaza4.geyserutils.spigot.api.form;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;
import me.zimzaza4.geyserutils.common.channel.GeyserUtilsChannels;
import me.zimzaza4.geyserutils.common.form.element.NpcDialogueButton;
import me.zimzaza4.geyserutils.common.packet.NpcDialogueFormDataCustomPayloadPacket;
import me.zimzaza4.geyserutils.spigot.GeyserUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.geysermc.floodgate.api.player.FloodgatePlayer;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

@NoArgsConstructor
@AllArgsConstructor
@Setter
@Getter
@Accessors(fluent = true)
public class NpcDialogueForm {

    public static Map<String, NpcDialogueForm> FORMS = new ConcurrentHashMap<>();
    private static final Map<String, UUID> FORM_OWNERS = new ConcurrentHashMap<>();

    String title;
    String dialogue;
    String skinData;
    Entity bindEntity;
    boolean hasNextForm = false;
    List<NpcDialogueButton> buttons;
    BiConsumer<String, Integer> handler;
    Consumer<String> closeHandler;

    public static boolean hasOpenForm(UUID playerId) {
        if (playerId == null) {
            return false;
        }
        for (Map.Entry<String, UUID> entry : FORM_OWNERS.entrySet()) {
            if (playerId.equals(entry.getValue())) {
                if (FORMS.containsKey(entry.getKey())) {
                    return true;
                }
                FORM_OWNERS.remove(entry.getKey(), playerId);
            }
        }
        return false;
    }

    public static NpcDialogueForm getOwnedForm(String formId, UUID playerId) {
        if (formId == null || playerId == null) {
            return null;
        }
        UUID owner = FORM_OWNERS.get(formId);
        if (!playerId.equals(owner)) {
            return null;
        }
        NpcDialogueForm form = FORMS.get(formId);
        if (form == null) {
            FORM_OWNERS.remove(formId, playerId);
        }
        return form;
    }

    public static void removeForm(String formId) {
        if (formId == null) {
            return;
        }
        FORMS.remove(formId);
        FORM_OWNERS.remove(formId);
    }

    public static void closeForm(FloodgatePlayer floodgatePlayer) {
        NpcDialogueFormDataCustomPayloadPacket data = new NpcDialogueFormDataCustomPayloadPacket(null, null, null, null, -1, null, "CLOSE", false);
        Player p = Bukkit.getPlayer(floodgatePlayer.getCorrectUniqueId());
        if (p != null) {
            p.sendPluginMessage(GeyserUtils.getInstance(), GeyserUtilsChannels.MAIN, GeyserUtils.getPacketManager().encodePacket(data));
        }
    }

    public void send(FloodgatePlayer floodgatePlayer) {
        String formId = UUID.randomUUID().toString();
        NpcDialogueFormDataCustomPayloadPacket data = new NpcDialogueFormDataCustomPayloadPacket(formId, title, dialogue, skinData, bindEntity.getEntityId(), buttons, "OPEN", hasNextForm);
        Player p = Bukkit.getPlayer(floodgatePlayer.getCorrectUniqueId());
        if (p != null) {

            FORMS.put(formId, this);
            FORM_OWNERS.put(formId, p.getUniqueId());

            p.sendPluginMessage(GeyserUtils.getInstance(), GeyserUtilsChannels.MAIN, GeyserUtils.getPacketManager().encodePacket(data));
            new BukkitRunnable() {

                @Override
                public void run() {
                    if (!FORMS.containsKey(formId)) {
                        FORM_OWNERS.remove(formId);
                        this.cancel();
                        return;
                    }
                    if (!p.isOnline()) {
                        removeForm(formId);
                        this.cancel();
                    }

                }
            }.runTaskTimerAsynchronously(GeyserUtils.getInstance(), 10, 10);
        }
    }
}
