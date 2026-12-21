package gg.novoclient.serverapi.velocity;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import gg.novoclient.serverapi.internal.NovoClientCore;
import gg.novoclient.serverapi.internal.Protocol;

import java.util.UUID;
import java.util.logging.Logger;

@Plugin(id = "novoclient-api", name = "NovoClientAPI", version = "1.0.0", url = "https://novoclient.gg",
		description = "Lets plugins set the Discord status of NovoClient players and turn client modules on or off.")
public final class NovoClientVelocity {
	private static final MinecraftChannelIdentifier CHANNEL = MinecraftChannelIdentifier.from(Protocol.CHANNEL);

	private final ProxyServer proxy;
	private NovoClientCore core;

	@Inject
	public NovoClientVelocity(ProxyServer proxy) {
		this.proxy = proxy;
	}

	@Subscribe
	public void onInitialize(ProxyInitializeEvent event) {
		core = new NovoClientCore(new NovoClientCore.Transport() {
			@Override
			public boolean isOnline(UUID player) {
				return proxy.getPlayer(player).isPresent();
			}

			@Override
			public void send(UUID player, byte[] data) {
				proxy.getPlayer(player).ifPresent(p -> p.sendPluginMessage(CHANNEL, data));
			}
		}, Logger.getLogger("NovoClientAPI"));
		proxy.getChannelRegistrar().register(CHANNEL);
		NovoClientCore.install(core);
	}

	@Subscribe
	public void onShutdown(ProxyShutdownEvent event) {
		NovoClientCore.install(null);
	}

	/** Reads the client's messages and still forwards them, so a backend running this plugin also sees the hello. */
	@Subscribe
	public void onPluginMessage(PluginMessageEvent event) {
		if (CHANNEL.equals(event.getIdentifier()) && event.getSource() instanceof Player player) {
			core.receive(player.getUniqueId(), event.getData());
		}
	}

	@Subscribe(priority = Short.MIN_VALUE)
	public void onDisconnect(DisconnectEvent event) {
		core.quit(event.getPlayer().getUniqueId());
	}
}
