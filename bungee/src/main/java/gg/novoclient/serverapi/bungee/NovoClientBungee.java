package gg.novoclient.serverapi.bungee;

import gg.novoclient.serverapi.internal.NovoClientCore;
import gg.novoclient.serverapi.internal.Protocol;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.event.PlayerDisconnectEvent;
import net.md_5.bungee.api.event.PluginMessageEvent;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.api.plugin.Plugin;
import net.md_5.bungee.event.EventHandler;
import net.md_5.bungee.event.EventPriority;

import java.util.UUID;

public final class NovoClientBungee extends Plugin implements Listener {
	private NovoClientCore core;

	@Override
	public void onEnable() {
		core = new NovoClientCore(new NovoClientCore.Transport() {
			@Override
			public boolean isOnline(UUID player) {
				return getProxy().getPlayer(player) != null;
			}

			@Override
			public void send(UUID player, byte[] data) {
				ProxiedPlayer online = getProxy().getPlayer(player);
				if (online != null) {
					online.sendData(Protocol.CHANNEL, data);
				}
			}
		}, getLogger());
		getProxy().registerChannel(Protocol.CHANNEL);
		getProxy().getPluginManager().registerListener(this, this);
		NovoClientCore.install(core);
	}

	@Override
	public void onDisable() {
		NovoClientCore.install(null);
		getProxy().unregisterChannel(Protocol.CHANNEL);
	}

	/** Reads the client's messages without cancelling them, so a backend running this plugin also sees the hello. */
	@EventHandler
	public void onPluginMessage(PluginMessageEvent event) {
		if (Protocol.CHANNEL.equals(event.getTag()) && event.getSender() instanceof ProxiedPlayer player) {
			core.receive(player.getUniqueId(), event.getData());
		}
	}

	@EventHandler(priority = EventPriority.HIGHEST)
	public void onDisconnect(PlayerDisconnectEvent event) {
		core.quit(event.getPlayer().getUniqueId());
	}
}
