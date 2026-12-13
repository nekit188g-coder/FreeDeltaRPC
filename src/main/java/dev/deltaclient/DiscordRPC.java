package dev.deltaclient;

import com.google.gson.JsonObject;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;

/** Minimal dependency-free Discord IPC client (Windows pipes + unix sockets). */
public class DiscordRPC {
	private final DeltaClient.Config cfg;
	private volatile boolean running = true;
	private final long startTime = System.currentTimeMillis() / 1000L;

	private RandomAccessFile pipe;
	private SocketChannel socket;

	public DiscordRPC(DeltaClient.Config cfg) {
		this.cfg = cfg;
	}

	public void stop() {
		running = false;
		close();
	}

	public void run() {
		while (running) {
			try {
				connect();
				handshake();
				while (running) {
					setActivity();
					Thread.sleep(15_000);
				}
			} catch (InterruptedException e) {
				return;
			} catch (Exception e) {
				close();
				try {
					Thread.sleep(10_000); // Discord not open yet / connection lost -> retry
				} catch (InterruptedException ex) {
					return;
				}
			}
		}
	}

	private void connect() throws IOException {
		boolean windows = System.getProperty("os.name").toLowerCase().contains("win");
		for (int i = 0; i < 10; i++) {
			try {
				if (windows) {
					pipe = new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + i, "rw");
					return;
				}
				for (String dir : unixDirs()) {
					Path p = Path.of(dir, "discord-ipc-" + i);
					if (!p.toFile().exists()) continue;
					socket = SocketChannel.open(StandardProtocolFamily.UNIX);
					socket.connect(UnixDomainSocketAddress.of(p));
					return;
				}
			} catch (IOException ignored) {
				close();
			}
		}
		throw new IOException("Discord IPC not found");
	}

	private static String[] unixDirs() {
		String[] vars = {"XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"};
		java.util.List<String> out = new java.util.ArrayList<>();
		for (String v : vars) {
			String s = System.getenv(v);
			if (s != null && !s.isEmpty()) {
				out.add(s);
				out.add(s + "/app/com.discordapp.Discord");
				out.add(s + "/snap.discord");
			}
		}
		out.add("/tmp");
		return out.toArray(new String[0]);
	}

	private void handshake() throws IOException {
		JsonObject o = new JsonObject();
		o.addProperty("v", 1);
		o.addProperty("client_id", cfg.clientId);
		write(0, o.toString());
		read();
	}

	private void setActivity() throws IOException {
		JsonObject activity = new JsonObject();
		activity.addProperty("details", "User:" + cfg.user);
		activity.addProperty("state", "UID:" + cfg.uid);

		JsonObject ts = new JsonObject();
		ts.addProperty("start", startTime);
		activity.add("timestamps", ts);

		JsonObject assets = new JsonObject();
		assets.addProperty("large_image", cfg.largeImageKey);
		assets.addProperty("large_text", "Delta Client");
		activity.add("assets", assets);

		JsonObject args = new JsonObject();
		args.addProperty("pid", ProcessHandle.current().pid());
		args.add("activity", activity);

		JsonObject root = new JsonObject();
		root.addProperty("cmd", "SET_ACTIVITY");
		root.add("args", args);
		root.addProperty("nonce", UUID.randomUUID().toString());

		write(1, root.toString());
		read();
	}

	private void write(int opcode, String json) throws IOException {
		byte[] data = json.getBytes(StandardCharsets.UTF_8);
		ByteBuffer buf = ByteBuffer.allocate(8 + data.length).order(ByteOrder.LITTLE_ENDIAN);
		buf.putInt(opcode).putInt(data.length).put(data);
		if (pipe != null) {
			pipe.write(buf.array());
		} else {
			buf.flip();
			while (buf.hasRemaining()) socket.write(buf);
		}
	}

	private void read() throws IOException {
		byte[] header = readFully(8);
		int len = ByteBuffer.wrap(header, 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
		if (len > 0) readFully(len);
	}

	private byte[] readFully(int n) throws IOException {
		byte[] b = new byte[n];
		if (pipe != null) {
			pipe.readFully(b);
		} else {
			ByteBuffer buf = ByteBuffer.wrap(b);
			while (buf.hasRemaining()) {
				if (socket.read(buf) < 0) throw new IOException("closed");
			}
		}
		return b;
	}

	private void close() {
		try { if (pipe != null) pipe.close(); } catch (IOException ignored) {}
		try { if (socket != null) socket.close(); } catch (IOException ignored) {}
		pipe = null;
		socket = null;
	}
}
