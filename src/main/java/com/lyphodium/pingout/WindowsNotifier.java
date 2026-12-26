package com.lyphodium.pingout;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.JNI;
import org.lwjgl.system.Library;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.SharedLibrary;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Zero-subprocess native desktop notifier.
 *
 * On Windows 10/11, invokes WinRT ToastNotificationManager directly in-process through
 * combase.dll and registers the per-user AppUserModelId via advapi32.dll RegSetKeyValueW
 * using LWJGL's already-loaded JNI bindings (no PowerShell, no external DLLs, ~1-3 ms per toast).
 */
public final class WindowsNotifier {
	private static final String APP_ID = "AmbarBochka.PingOut";
	private static final String APP_ID_KEY = "Software\\Classes\\AppUserModelId\\" + APP_ID;
	private static final String FALLBACK_APP_ID = "{1AC14E77-02E7-4E5D-B744-2EB1AE5198B7}\\WindowsPowerShell\\v1.0\\powershell.exe";
	private static final String ICON_RESOURCE = "/assets/" + PingOut.MOD_ID + "/icon.png";
	private static final int MAX_PENDING = 4;

	private static final long HKEY_CURRENT_USER = 0x80000001L;
	private static final int REG_SZ = 1;
	private static final int RO_INIT_MULTITHREADED = 1;
	private static final int RPC_E_CHANGED_MODE = 0x80010106;

	private static final boolean IS_WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
	private static final boolean IS_MAC = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");

	private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "PingOut-Notifier");
		t.setDaemon(true);
		return t;
	});

	private static final AtomicInteger PENDING = new AtomicInteger();

	private static boolean prepared;
	private static Path iconPath;
	private static String iconUriEscaped = "";

	// Cached native WinRT handles (accessed strictly on the PingOut-Notifier thread)
	private static boolean winrtReady;
	private static boolean winrtFailed;
	private static long fnCreateString;
	private static long fnDeleteString;
	private static long fnGetFactory;
	private static long xmlFactory;
	private static long toastFactory;
	private static long toastNotifier;
	private static ByteBuffer iidXmlDocIO;

	private WindowsNotifier() {
	}

	public static void prepareAsync() {
		EXECUTOR.execute(WindowsNotifier::ensurePrepared);
	}

	public static void send(String title, String body, String attribution, boolean playOsSound) {
		if (PENDING.get() >= MAX_PENDING) {
			return;
		}
		PENDING.incrementAndGet();

		String safeTitle = PingOutMatcher.truncate(title == null ? PingOut.MOD_NAME : title, 120);
		String safeBody = PingOutMatcher.truncate(body == null ? "" : body, 260);
		String safeAttr = PingOutMatcher.truncate(attribution == null ? "" : attribution, 60);

		EXECUTOR.execute(() -> {
			try {
				ensurePrepared();
				if (IS_WINDOWS) {
					if (!sendNativeWinRtToast(safeTitle, safeBody, safeAttr, playOsSound)) {
						PingOut.LOGGER.debug("Native WinRT toast unavailable; skipping popup");
					}
				} else if (IS_MAC) {
					sendMacNotification(safeTitle, safeBody, playOsSound);
				} else {
					sendLinuxNotification(safeTitle, safeBody);
				}
			} catch (Throwable t) {
				PingOut.LOGGER.warn("Failed to display system notification: {}", t.getMessage());
			} finally {
				PENDING.decrementAndGet();
			}
		});
	}

	private static void ensurePrepared() {
		if (prepared) {
			return;
		}
		prepared = true;
		try {
			Path assetDir = PingOutPlatform.configDir().resolve(PingOut.MOD_ID);
			Files.createDirectories(assetDir);
			Path target = assetDir.resolve("icon.png");
			try (InputStream in = WindowsNotifier.class.getResourceAsStream(ICON_RESOURCE)) {
				if (in != null) {
					Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
					iconPath = target.toAbsolutePath();
					iconUriEscaped = xmlEscape(iconPath.toUri().toASCIIString());
				}
			}
		} catch (IOException | RuntimeException e) {
			PingOut.LOGGER.debug("Could not extract notification icon", e);
		}

		if (IS_WINDOWS) {
			registerAppUserModelId();
			ensureWinRt();
		}
	}

	private static void registerAppUserModelId() {
		try {
			SharedLibrary advapi32 = Library.loadNative(WindowsNotifier.class, "advapi32", "advapi32.dll", false);
			long fnRegSetKeyValueW = advapi32.getFunctionAddress("RegSetKeyValueW");
			if (fnRegSetKeyValueW == 0L) {
				return;
			}
			setRegSz(fnRegSetKeyValueW, APP_ID_KEY, "DisplayName", PingOut.MOD_NAME);
			setRegSz(fnRegSetKeyValueW, APP_ID_KEY, "IconBackgroundColor", "FF111D19");
			if (iconPath != null) {
				setRegSz(fnRegSetKeyValueW, APP_ID_KEY, "IconUri", iconPath.toString());
			}
		} catch (Throwable t) {
			PingOut.LOGGER.debug("Could not register AppUserModelId via advapi32", t);
		}
	}

	private static void setRegSz(long fnRegSetKeyValueW, String subKey, String valueName, String data) {
		ByteBuffer subKeyBuf = MemoryUtil.memUTF16(subKey, true);
		ByteBuffer nameBuf = MemoryUtil.memUTF16(valueName, true);
		ByteBuffer dataBuf = MemoryUtil.memUTF16(data, true);
		try {
			int rc = JNI.callPPPPPPI(
					HKEY_CURRENT_USER,
					MemoryUtil.memAddress(subKeyBuf),
					MemoryUtil.memAddress(nameBuf),
					REG_SZ,
					MemoryUtil.memAddress(dataBuf),
					dataBuf.remaining(),
					fnRegSetKeyValueW
			);
			if (rc != 0) {
				PingOut.LOGGER.debug("RegSetKeyValueW({}) returned {}", valueName, rc);
			}
		} finally {
			MemoryUtil.memFree(dataBuf);
			MemoryUtil.memFree(nameBuf);
			MemoryUtil.memFree(subKeyBuf);
		}
	}

	private static boolean ensureWinRt() {
		if (winrtReady) {
			return true;
		}
		if (winrtFailed) {
			return false;
		}
		try (MemoryStack stack = MemoryStack.stackPush()) {
			SharedLibrary combase = Library.loadNative(WindowsNotifier.class, "combase", "combase.dll", false);
			long fnRoInit = combase.getFunctionAddress("RoInitialize");
			fnCreateString = combase.getFunctionAddress("WindowsCreateString");
			fnDeleteString = combase.getFunctionAddress("WindowsDeleteString");
			fnGetFactory = combase.getFunctionAddress("RoGetActivationFactory");
			if (fnRoInit == 0L || fnCreateString == 0L || fnDeleteString == 0L || fnGetFactory == 0L) {
				winrtFailed = true;
				return false;
			}

			int initHr = JNI.callI(RO_INIT_MULTITHREADED, fnRoInit);
			if (initHr < 0 && initHr != RPC_E_CHANGED_MODE) {
				PingOut.LOGGER.warn("RoInitialize failed: 0x{}", Integer.toHexString(initHr));
				winrtFailed = true;
				return false;
			}

			ByteBuffer iidActFactory = guid(stack, 0x00000035, (short) 0x0000, (short) 0x0000, 0xC000_0000_0000_0046L);
			ByteBuffer iidToastFactory = guid(stack, 0x04124b20, (short) 0x82c6, (short) 0x4229, 0xb109_fd9ed4662b53L);
			ByteBuffer iidToastMgr = guid(stack, 0x50ac103f, (short) 0xd235, (short) 0x4598, 0xbbef_98fe4d1a3ad4L);
			iidXmlDocIO = allocPersistentGuid(0x6cd0e74e, (short) 0xee65, (short) 0x4489, 0x9ebf_ca43e87ba637L);

			xmlFactory = getActivationFactory(stack, "Windows.Data.Xml.Dom.XmlDocument", iidActFactory);
			toastFactory = getActivationFactory(stack, "Windows.UI.Notifications.ToastNotification", iidToastFactory);
			long mgr = getActivationFactory(stack, "Windows.UI.Notifications.ToastNotificationManager", iidToastMgr);
			try {
				toastNotifier = createNotifier(stack, mgr, APP_ID);
				if (toastNotifier == 0L) {
					toastNotifier = createNotifier(stack, mgr, FALLBACK_APP_ID);
				}
			} finally {
				release(mgr);
			}

			if (xmlFactory == 0L || toastFactory == 0L || toastNotifier == 0L) {
				release(toastNotifier);
				release(toastFactory);
				release(xmlFactory);
				toastNotifier = 0L;
				toastFactory = 0L;
				xmlFactory = 0L;
				winrtFailed = true;
				return false;
			}

			winrtReady = true;
			return true;
		} catch (Throwable t) {
			PingOut.LOGGER.warn("Failed to initialize native Windows toast API", t);
			winrtFailed = true;
			return false;
		}
	}

	private static boolean sendNativeWinRtToast(String title, String body, String attribution, boolean playOsSound) {
		if (!ensureWinRt()) {
			return false;
		}
		String xml = buildToastXml(title, body, attribution, playOsSound);
		long xmlDoc = 0L;
		long xmlDocIO = 0L;
		long toast = 0L;
		try (MemoryStack stack = MemoryStack.stackPush()) {
			PointerBuffer out = stack.mallocPointer(1);

			// 1. Activate fresh XmlDocument instance from cached factory (IActivationFactory slot 6)
			int hr = JNI.invokePPI(xmlFactory, MemoryUtil.memAddress(out), vtblFn(xmlFactory, 6));
			if (hr < 0) {
				PingOut.LOGGER.debug("ActivateInstance XmlDocument failed: 0x{}", Integer.toHexString(hr));
				return false;
			}
			xmlDoc = out.get(0);

			// 2. Query IXmlDocumentIO and call LoadXml (slot 6)
			hr = JNI.invokePPPI(xmlDoc, MemoryUtil.memAddress(iidXmlDocIO), MemoryUtil.memAddress(out), vtblFn(xmlDoc, 0));
			if (hr < 0) {
				PingOut.LOGGER.debug("QI IXmlDocumentIO failed: 0x{}", Integer.toHexString(hr));
				return false;
			}
			xmlDocIO = out.get(0);

			long hXml = createHString(stack, xml);
			try {
				hr = JNI.invokePPI(xmlDocIO, hXml, vtblFn(xmlDocIO, 6));
			} finally {
				JNI.callPI(hXml, fnDeleteString);
			}
			if (hr < 0) {
				PingOut.LOGGER.debug("LoadXml failed: 0x{}", Integer.toHexString(hr));
				return false;
			}

			// 3. CreateToastNotification (IToastNotificationFactory slot 6)
			hr = JNI.invokePPPI(toastFactory, xmlDoc, MemoryUtil.memAddress(out), vtblFn(toastFactory, 6));
			if (hr < 0) {
				PingOut.LOGGER.debug("CreateToastNotification failed: 0x{}", Integer.toHexString(hr));
				return false;
			}
			toast = out.get(0);

			// 4. Show (IToastNotifier slot 6)
			hr = JNI.invokePPI(toastNotifier, toast, vtblFn(toastNotifier, 6));
			if (hr < 0) {
				PingOut.LOGGER.debug("ToastNotifier.Show failed: 0x{}", Integer.toHexString(hr));
				return false;
			}
			return true;
		} finally {
			release(toast);
			release(xmlDocIO);
			release(xmlDoc);
		}
	}

	private static String buildToastXml(String title, String body, String attribution, boolean playOsSound) {
		StringBuilder sb = new StringBuilder(320);
		sb.append("<toast><visual><binding template='ToastGeneric'>");
		if (!iconUriEscaped.isEmpty()) {
			sb.append("<image placement='appLogoOverride' src='").append(iconUriEscaped).append("'/>");
		}
		sb.append("<text>");
		appendXmlEscaped(sb, title);
		sb.append("</text><text>");
		appendXmlEscaped(sb, body);
		sb.append("</text>");
		if (attribution != null && !attribution.isEmpty()) {
			sb.append("<text placement='attribution'>");
			appendXmlEscaped(sb, attribution);
			sb.append("</text>");
		}
		sb.append("</binding></visual>");
		if (!playOsSound) {
			sb.append("<audio silent='true'/>");
		}
		sb.append("</toast>");
		return sb.toString();
	}

	private static String xmlEscape(String value) {
		StringBuilder sb = new StringBuilder(value.length() + 8);
		appendXmlEscaped(sb, value);
		return sb.toString();
	}

	private static void appendXmlEscaped(StringBuilder sb, String value) {
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			switch (c) {
				case '&' -> sb.append("&amp;");
				case '<' -> sb.append("&lt;");
				case '>' -> sb.append("&gt;");
				case '"' -> sb.append("&quot;");
				case '\'' -> sb.append("&apos;");
				default -> {
					if (c >= 0x20 || c == '\t' || c == '\n' || c == '\r') {
						sb.append(c);
					}
				}
			}
		}
	}

	private static long getActivationFactory(MemoryStack stack, String className, ByteBuffer iid) {
		PointerBuffer out = stack.mallocPointer(1);
		long hClass = createHString(stack, className);
		try {
			int hr = JNI.callPPPI(hClass, MemoryUtil.memAddress(iid), MemoryUtil.memAddress(out), fnGetFactory);
			if (hr < 0) {
				PingOut.LOGGER.debug("RoGetActivationFactory({}) failed: 0x{}", className, Integer.toHexString(hr));
				return 0L;
			}
			return out.get(0);
		} finally {
			JNI.callPI(hClass, fnDeleteString);
		}
	}

	private static long createNotifier(MemoryStack stack, long mgr, String appId) {
		if (mgr == 0L) {
			return 0L;
		}
		PointerBuffer out = stack.mallocPointer(1);
		long hAppId = createHString(stack, appId);
		try {
			int hr = JNI.invokePPPI(mgr, hAppId, MemoryUtil.memAddress(out), vtblFn(mgr, 7));
			return hr >= 0 ? out.get(0) : 0L;
		} finally {
			JNI.callPI(hAppId, fnDeleteString);
		}
	}

	private static long createHString(MemoryStack stack, String text) {
		ByteBuffer utf16 = MemoryUtil.memUTF16(text, false);
		PointerBuffer out = stack.mallocPointer(1);
		try {
			int len = utf16.remaining() >>> 1;
			int hr = JNI.callPPPI(MemoryUtil.memAddress(utf16), len, MemoryUtil.memAddress(out), fnCreateString);
			if (hr < 0) {
				throw new RuntimeException("WindowsCreateString failed: 0x" + Integer.toHexString(hr));
			}
			return out.get(0);
		} finally {
			MemoryUtil.memFree(utf16);
		}
	}

	private static long vtblFn(long comPtr, int slot) {
		long vtbl = MemoryUtil.memGetAddress(comPtr);
		return MemoryUtil.memGetAddress(vtbl + (long) slot * 8L);
	}

	private static void release(long comPtr) {
		if (comPtr != 0L) {
			JNI.invokePI(comPtr, vtblFn(comPtr, 2));
		}
	}

	private static ByteBuffer guid(MemoryStack stack, int d1, short d2, short d3, long d4) {
		ByteBuffer b = stack.malloc(16).order(ByteOrder.LITTLE_ENDIAN);
		b.putInt(d1).putShort(d2).putShort(d3);
		b.order(ByteOrder.BIG_ENDIAN).putLong(d4);
		b.flip();
		return b;
	}

	private static ByteBuffer allocPersistentGuid(int d1, short d2, short d3, long d4) {
		ByteBuffer b = MemoryUtil.memAlloc(16).order(ByteOrder.LITTLE_ENDIAN);
		b.putInt(d1).putShort(d2).putShort(d3);
		b.order(ByteOrder.BIG_ENDIAN).putLong(d4);
		b.flip();
		return b;
	}

	private static void sendMacNotification(String title, String body, boolean playSound)
			throws IOException, InterruptedException {
		String escTitle = title.replace("\\", "\\\\").replace("\"", "\\\"");
		String escBody = body.replace("\\", "\\\\").replace("\"", "\\\"");
		String script = "display notification \"" + escBody + "\" with title \"" + escTitle + "\""
				+ (playSound ? " sound name \"default\"" : "");
		Process proc = new ProcessBuilder("osascript", "-e", script).start();
		proc.waitFor(5, TimeUnit.SECONDS);
	}

	private static void sendLinuxNotification(String title, String body)
			throws IOException, InterruptedException {
		ProcessBuilder pb = iconPath != null
				? new ProcessBuilder("notify-send", "-a", PingOut.MOD_NAME, "-i", iconPath.toString(), title, body)
				: new ProcessBuilder("notify-send", "-a", PingOut.MOD_NAME, title, body);
		Process proc = pb.start();
		proc.waitFor(5, TimeUnit.SECONDS);
	}
}
