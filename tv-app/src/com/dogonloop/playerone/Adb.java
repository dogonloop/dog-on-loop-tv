package com.dogonloop.playerone;
import android.content.Context;
import android.provider.Settings;
import android.util.Base64;
import java.io.*;
import java.math.BigInteger;
import java.net.*;
import java.nio.*;
import java.security.*;
import java.security.interfaces.*;
import java.security.spec.PKCS8EncodedKeySpec;
import javax.crypto.Cipher;
/** Gives this TV the few orders that otherwise come from a computer: switching its own home screen on and off. It talks only to the TV itself, and the TV asks its owner once whether that is allowed. */
final class Adb implements Closeable {
  private static final int CNXN = 0x4e584e43, AUTH = 0x48545541, OPEN = 0x4e45504f, OKAY = 0x59414b4f, CLSE = 0x45534c43, WRTE = 0x45545257, WORDS = 64;
  private final Socket s = new Socket(); private DataInputStream in; private OutputStream out; private int next = 1, cmd, a0, a1; private byte[] data; private final Context c; private int was = -1;
  private Adb(Context c) { this.c = c; }

  /** asks runs when the TV shows its question. */
  static Adb open(Context c, Runnable asks) throws Exception {
    Adb a = new Adb(c); try { a.on(); a.hello(asks); return a; } catch (Exception e) { a.close(); throw e; }
  }
  /** Only when the TV has said yes before. It never shows a question. */ static Adb quiet(Context c) throws Exception { return open(c, null); }
  /** Debugging is only on while it is needed. */
  private void on() throws Exception {
    was = Settings.Global.getInt(c.getContentResolver(), "adb_enabled", 0); if (was != 1) { Settings.Global.putInt(c.getContentResolver(), "development_settings_enabled", 1); Settings.Global.putInt(c.getContentResolver(), "adb_enabled", 1); }
    for (int i = 0; ; i++) try { new Socket().close(); s.connect(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 5555), 1500); break; } catch (IOException e) { if (i >= (was == 1 ? 0 : 8)) throw new IOException("no service"); Thread.sleep(700); }
    s.setSoTimeout(9000); in = new DataInputStream(new BufferedInputStream(s.getInputStream())); out = s.getOutputStream();
  }
  private void hello(Runnable asks) throws Exception {
    KeyPair k = key(c.getFilesDir()); send(CNXN, 0x01000000, 4096, "host::dogonloop\0".getBytes("UTF-8")); for (int tries = 0; tries < 6; tries++) { read(); if (cmd == CNXN) { s.setSoTimeout(30_000); return; } if (cmd != AUTH || a0 != 1) continue; if (tries == 0) send(AUTH, 2, 0, sign(k.getPrivate(), data)); else if (asks == null) throw new IOException("not allowed"); else { send(AUTH, 3, 0, (name((RSAPublicKey) k.getPublic()) + "\0").getBytes("UTF-8")); s.setSoTimeout(75_000); asks.run(); } } throw new IOException("not allowed");
  }
  String shell(String order) throws IOException {
    int id = next++; send(OPEN, id, 0, ("shell:" + order + "\0").getBytes("UTF-8")); ByteArrayOutputStream o = new ByteArrayOutputStream(); while (true) { read(); if (a1 != id) continue; if (cmd == WRTE) { o.write(data); send(OKAY, id, a0, new byte[0]); } else if (cmd == CLSE) { send(CLSE, id, a0, new byte[0]); return o.toString("UTF-8").trim(); } }
  }
  private void send(int cmd, int x, int y, byte[] d) throws IOException { int sum = 0; for (byte b : d) sum += b & 255; ByteBuffer b = ByteBuffer.allocate(24 + d.length).order(ByteOrder.LITTLE_ENDIAN); b.putInt(cmd).putInt(x).putInt(y).putInt(d.length).putInt(sum).putInt(~cmd).put(d); out.write(b.array()); out.flush(); }
  private void read() throws IOException { byte[] h = new byte[24]; in.readFully(h); ByteBuffer b = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN); cmd = b.getInt(); a0 = b.getInt(); a1 = b.getInt(); int n = b.getInt(); if (n < 0 || n > 1 << 20) throw new IOException("odd answer"); data = new byte[n]; in.readFully(data); }
  @Override public void close() { try { s.close(); } catch (IOException e) { /* gone already */ } if (was == 0) try { Settings.Global.putInt(c.getContentResolver(), "adb_enabled", 0); } catch (SecurityException e) { /* it stays on */ } was = -1; }

  // ---- this TV's own key. It never leaves the TV
  private static KeyPair key(File dir) throws Exception {
    File f = new File(dir, "tv.key"); KeyFactory k = KeyFactory.getInstance("RSA"); if (f.exists()) try (InputStream i = new FileInputStream(f)) { RSAPrivateCrtKey p = (RSAPrivateCrtKey) k.generatePrivate(new PKCS8EncodedKeySpec(Net.all(i))); return new KeyPair(k.generatePublic(new java.security.spec.RSAPublicKeySpec(p.getModulus(), p.getPublicExponent())), p); } catch (GeneralSecurityException | ClassCastException e) { /* damaged: a new one */ }
    KeyPairGenerator g = KeyPairGenerator.getInstance("RSA"); g.initialize(2048); KeyPair p = g.generateKeyPair(); try (OutputStream o = new FileOutputStream(f)) { o.write(p.getPrivate().getEncoded()); } return p;
  }
  static byte[] sign(PrivateKey k, byte[] token) throws GeneralSecurityException { byte[] head = {0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14}, all = java.util.Arrays.copyOf(head, head.length + token.length); System.arraycopy(token, 0, all, head.length, token.length); Cipher c = Cipher.getInstance("RSA/ECB/PKCS1Padding"); c.init(Cipher.ENCRYPT_MODE, k); return c.doFinal(all); }
  /** The public key the way Android's debugging service writes it. */
  static byte[] pack(RSAPublicKey k) {
    BigInteger n = k.getModulus(), r32 = BigInteger.ONE.shiftLeft(32); ByteBuffer b = ByteBuffer.allocate(12 + 8 * WORDS).order(ByteOrder.LITTLE_ENDIAN); b.putInt(WORDS).putInt(n.mod(r32).modInverse(r32).negate().intValue()); little(b, n); little(b, BigInteger.ONE.shiftLeft(64 * WORDS).mod(n)); b.putInt(k.getPublicExponent().intValue()); return b.array();
  }
  private static void little(ByteBuffer b, BigInteger v) { byte[] x = v.toByteArray(); for (int i = 0; i < 4 * WORDS; i++) b.put(i < x.length ? x[x.length - 1 - i] : 0); }
  private static String name(RSAPublicKey k) { return Base64.encodeToString(pack(k), Base64.NO_WRAP) + " DogOnLoop@this-TV"; }
}
