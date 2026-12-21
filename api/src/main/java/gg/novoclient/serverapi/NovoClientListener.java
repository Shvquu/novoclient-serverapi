package gg.novoclient.serverapi;

/**
 * Callbacks from the API. They run on the network or main thread of the platform: keep them short and do not block.
 */
public interface NovoClientListener {

	/** A player's NovoClient completed the handshake. Their stored state has already been sent. */
	default void onHandshake(NovoPlayer player) {
	}

	/** The client reported what it applied after a change. */
	default void onStatus(NovoPlayer player, ClientStatus status) {
	}
}
