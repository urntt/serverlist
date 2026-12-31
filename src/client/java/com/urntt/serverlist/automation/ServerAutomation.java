package com.urntt.serverlist.automation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.urntt.serverlist.ServerListClient;
import java.util.List;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What a player set for one server: whether to reconnect to it automatically, and what to do after joining it.
 *
 * <p>It is attached to the {@link ServerData} and saved with it in vanilla's {@code servers.dat}, so it stays with
 * the server when the player renames it, changes its address or reorders the list.
 */
public record ServerAutomation(ReconnectOverride reconnect, JoinTrigger trigger, List<JoinAction> actions) {
	public static final ServerAutomation DEFAULT = new ServerAutomation(ReconnectOverride.FOLLOW, JoinTrigger.EVERY_JOIN, List.of());

	/** The key of these settings in a server's entry in {@code servers.dat}. */
	private static final String TAG_KEY = ServerListClient.MOD_ID;

	private static final Codec<ServerAutomation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ReconnectOverride.CODEC.optionalFieldOf("reconnect", DEFAULT.reconnect).forGetter(ServerAutomation::reconnect),
			JoinTrigger.CODEC.optionalFieldOf("trigger", DEFAULT.trigger).forGetter(ServerAutomation::trigger),
			JoinAction.CODEC.listOf().optionalFieldOf("actions", DEFAULT.actions).forGetter(ServerAutomation::actions)
	).apply(instance, ServerAutomation::new));

	private static final Logger LOGGER = LoggerFactory.getLogger(ServerListClient.MOD_ID);

	public ServerAutomation {
		actions = List.copyOf(actions);
	}

	public static ServerAutomation of(final ServerData server) {
		return ((ServerDataExt) server).serverlist$automation();
	}

	public void applyTo(final ServerData server) {
		((ServerDataExt) server).serverlist$setAutomation(this);
	}

	/** Adds these settings to a server's entry; the defaults leave the entry as vanilla writes it. */
	public void write(final CompoundTag serverTag) {
		if (!this.equals(DEFAULT)) {
			serverTag.store(TAG_KEY, CODEC, this);
		}
	}

	/**
	 * Reads the settings from a server's entry. Damaged settings fall back to the defaults. The warning leaves out what
	 * was read, because join actions can hold a password; {@link CompoundTag#read} would log it.
	 */
	public static ServerAutomation read(final CompoundTag serverTag, final String serverName) {
		Tag tag = serverTag.get(TAG_KEY);
		if (tag == null) {
			return DEFAULT;
		}
		return CODEC.parse(NbtOps.INSTANCE, tag).result().orElseGet(() -> {
			LOGGER.warn("The automatic reconnecting and join action settings of server {} are damaged, using the defaults", serverName);
			return DEFAULT;
		});
	}
}
