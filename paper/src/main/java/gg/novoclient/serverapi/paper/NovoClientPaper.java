package gg.novoclient.serverapi.paper;

import gg.novoclient.serverapi.internal.NovoClientCore;
import gg.novoclient.serverapi.internal.Protocol;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.util.UUID;

/**
 * Paper and Folia. Nothing here touches the world, so no scheduler is needed: plugin messages are network packets
 * and Paper/Folia allow sending them from any thread.
 */
public final class NovoClientPaper extends JavaPlugin implements Listener, PluginMessageListener {
	private NovoClientCore core;

	@Override
	public void onEnable() {
		core = new NovoClientCore(new NovoClientCore.Transport() {
			@Override
			public boolean isOnline(UUID player) {
				return getServer().getPlayer(player) != null;
			}

			@Override
			public void send(UUID player, byte[] data) {
				Player online = getServer().getPlayer(player);
				if (online != null) {
					online.sendPluginMessage(NovoClientPaper.this, Protocol.CHANNEL, data);
				}
			}
		}, getLogger());
		getServer().getMessenger().registerOutgoingPluginChannel(this, Protocol.CHANNEL);
		getServer().getMessenger().registerIncomingPluginChannel(this, Protocol.CHANNEL, this);
		getServer().getPluginManager().registerEvents(this, this);
		NovoClientCore.install(core);
	}

	@Override
	public void onDisable() {
		NovoClientCore.install(null);
		getServer().getMessenger().unregisterOutgoingPluginChannel(this);
		getServer().getMessenger().unregisterIncomingPluginChannel(this);
	}

	@Override
	public void onPluginMessageReceived(String channel, Player player, byte[] message) {
		if (Protocol.CHANNEL.equals(channel)) {
			core.receive(player.getUniqueId(), message);
		}
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onQuit(PlayerQuitEvent event) {
		core.quit(event.getPlayer().getUniqueId());
	}
}
