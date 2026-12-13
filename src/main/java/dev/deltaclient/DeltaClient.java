package dev.deltaclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;

public class DeltaClient implements ClientModInitializer {
	public static final Logger LOGGER = LoggerFactory.getLogger("DeltaClient");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** Config: .minecraft/config/deltaclient.json */
	public static class Config {
		/** Application ID from https://discord.com/developers/applications (app name = "Delta Client") */
		public String clientId = "PUT_YOUR_APPLICATION_ID_HERE";
		public String user = "defff";
		public String uid = "129";
		/** Name of the image asset uploaded in Rich Presence -> Art Assets */
		public String largeImageKey = "icon";
	}

	@Override
	public void onInitializeClient() {
		Config cfg = loadConfig();
		if (cfg.clientId == null || cfg.clientId.startsWith("PUT_")) {
			LOGGER.warn("Delta Client: set clientId in config/deltaclient.json to enable Discord RPC");
			return;
		}
		DiscordRPC rpc = new DiscordRPC(cfg);
		Thread t = new Thread(rpc::run, "DeltaClient-DiscordRPC");
		t.setDaemon(true);
		t.start();
		Runtime.getRuntime().addShutdownHook(new Thread(rpc::stop));
	}

	private static Config loadConfig() {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("deltaclient.json");
		try {
			if (Files.exists(file)) {
				Config c = GSON.fromJson(Files.readString(file), Config.class);
				if (c != null) return c;
			}
			Config c = new Config();
			Files.writeString(file, GSON.toJson(c));
			return c;
		} catch (Exception e) {
			LOGGER.error("Failed to load config", e);
			return new Config();
		}
	}
}
