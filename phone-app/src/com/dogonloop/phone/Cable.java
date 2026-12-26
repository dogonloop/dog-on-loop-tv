package com.dogonloop.phone;
import android.net.Network;
import android.util.Base64;
import java.io.*;
import java.math.BigInteger;
import java.net.*;
import java.nio.*;
import java.security.*;
import java.security.interfaces.*;
import java.security.spec.*;
import java.util.function.IntConsumer;
import javax.crypto.Cipher;
/** The way a computer talks to an Android TV when debugging is on, from this phone: orders, and a file. The TV asks its owner once before it listens. */
final class Cable implements Closeable {
  static final int PORT = 5555; private static final int CNXN = 0x4e584e43, AUTH = 0x48545541, OPEN = 0x4e45504f, OKAY = 0x59414b4f, CLSE = 0x45534c43, WRTE = 0x45545257, STLS = 0x534c5453, WORDS = 64;
  /** The TV said no, or nobody answered its question. */ static final class No extends IOException { No(String s) { super(s); } }
  /** This door only opens with a code that the TV shows. */ static final class Code extends IOException { }
  private final Socket s = new Socket(); private DataInputStream in; private OutputStream out; private int next = 1, cmd, a0, a1, most = 4096; private byte[] data;
  private Cable() { }

  /** asks runs when the TV shows its question. Without it, nothing is asked: it works only if the TV has said yes to this phone before. */
  static Cable open(File dir, String host, int port, Network w, Runnable asks) throws Exception {
    Cable c = new Cable(); try { if (w != null) try { w.bindSocket(c.s); } catch (IOException e) { /* the usual way then */ } c.s.connect(new InetSocketAddress(host, port), 5000); c.s.setTcpNoDelay(true); c.s.setSoTimeout(12_000); c.in = new DataInputStream(new BufferedInputStream(c.s.getInputStream(), 1 << 16)); c.out = c.s.getOutputStream(); c.hello(key(dir), asks); return c; } catch (Exception e) { c.close(); throw e; }
  }
  private void hello(KeyPair k, Runnable asks) throws Exception {
    send(CNXN, 0x01000000, 1 << 18, "host::dogonloop\0".getBytes("UTF-8")); boolean asked = false;
    try {
      for (int tries = 0; tries < 8; tries++) {
        read(); if (cmd == CNXN) { most = Math.max(4096, Math.min(a1, 1 << 18)); return; } if (cmd == STLS) throw new Code(); if (cmd != AUTH || a0 != 1) continue;
        if (tries == 0) send(AUTH, 2, 0, sign(k.getPrivate(), data)); else if (asks == null) throw new No("only quietly"); else if (!asked) { asked = true; send(AUTH, 3, 0, (Base64.encodeToString(pack((RSAPublicKey) k.getPublic()), Base64.NO_WRAP) + " DogOnLoop@phone\0").getBytes("UTF-8")); s.setSoTimeout(90_000); asks.run(); }
      }
    } catch (SocketTimeoutException | EOFException | SocketException e) { if (asked) throw new No("no answer"); throw e; }
    throw new No("not allowed");
  }
  /** One order. Gives back what the TV wrote. */
  String shell(String order, int seconds) throws IOException { return talk("shell:" + order, null, 0, seconds, null); }
  String shell(String order) throws IOException { return shell(order, 40); }
  /** Sends a file into an order that reads it. */
  String feed(String order, InputStream file, long size, IntConsumer percent) throws IOException { return talk("exec:" + order, file, size, 120, percent); }

  private String talk(String what, InputStream file, long size, int seconds, IntConsumer percent) throws IOException {
    int id = next++, other = 0, was = -1; long sent = 0; byte[] b = file == null ? null : new byte[most]; ByteArrayOutputStream o = new ByteArrayOutputStream(); s.setSoTimeout(seconds * 1000); send(OPEN, id, 0, (what + "\0").getBytes("UTF-8"));
    while (true) {
      read(); if (a1 != id) continue;
      if (cmd == OKAY) { other = a0; if (file == null || sent >= size) continue; int n = 0; while (n < b.length && sent + n < size) { int r = file.read(b, n, (int) Math.min(b.length - n, size - sent - n)); if (r < 0) throw new EOFException("file too short"); n += r; } send(WRTE, id, other, n == b.length ? b : java.util.Arrays.copyOf(b, n)); sent += n; int p = (int) (sent * 100 / size); if (p != was && percent != null) percent.accept(was = p); if (sent >= size) s.setSoTimeout(300_000); }
      else if (cmd == WRTE) { o.write(data); send(OKAY, id, a0, new byte[0]); }
      else if (cmd == CLSE) { send(CLSE, id, a0, new byte[0]); if (sent < size) throw new IOException("stopped: " + o.toString("UTF-8")); return o.toString("UTF-8").replace("\r", "").trim(); }
    }
  }
  private void send(int cmd, int x, int y, byte[] d) throws IOException { int sum = 0; for (byte b : d) sum += b & 255; ByteBuffer b = ByteBuffer.allocate(24 + d.length).order(ByteOrder.LITTLE_ENDIAN); b.putInt(cmd).putInt(x).putInt(y).putInt(d.length).putInt(sum).putInt(~cmd).put(d); out.write(b.array()); out.flush(); }
  private void read() throws IOException { byte[] h = new byte[24]; in.readFully(h); ByteBuffer b = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN); cmd = b.getInt(); a0 = b.getInt(); a1 = b.getInt(); int n = b.getInt(); if (n < 0 || n > 1 << 20) throw new IOException("odd answer"); data = new byte[n]; in.readFully(data); }
  @Override public void close() { try { s.close(); } catch (IOException e) { /* gone already */ } }

  // ---- this phone's own key. It never leaves the phone
  private static synchronized KeyPair key(File dir) throws Exception {
    File f = new File(dir, "cable.key"); KeyFactory k = KeyFactory.getInstance("RSA"); if (f.exists()) try (InputStream i = new FileInputStream(f)) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; for (int n; (n = i.read(b)) > 0; ) o.write(b, 0, n); RSAPrivateCrtKey p = (RSAPrivateCrtKey) k.generatePrivate(new PKCS8EncodedKeySpec(o.toByteArray())); return new KeyPair(k.generatePublic(new RSAPublicKeySpec(p.getModulus(), p.getPublicExponent())), p); } catch (GeneralSecurityException | ClassCastException e) { /* damaged: a new one */ }
    KeyPairGenerator g = KeyPairGenerator.getInstance("RSA"); g.initialize(2048); KeyPair p = g.generateKeyPair(); try (OutputStream o = new FileOutputStream(f)) { o.write(p.getPrivate().getEncoded()); } return p;
  }
  private static byte[] sign(PrivateKey k, byte[] token) throws GeneralSecurityException { byte[] head = {0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14}, all = java.util.Arrays.copyOf(head, head.length + token.length); System.arraycopy(token, 0, all, head.length, token.length); Cipher c = Cipher.getInstance("RSA/ECB/PKCS1Padding"); c.init(Cipher.ENCRYPT_MODE, k); return c.doFinal(all); }
  /** The public key the way Android's debugging service writes it. */
  private static byte[] pack(RSAPublicKey k) {
    BigInteger n = k.getModulus(), r32 = BigInteger.ONE.shiftLeft(32); ByteBuffer b = ByteBuffer.allocate(12 + 8 * WORDS).order(ByteOrder.LITTLE_ENDIAN); b.putInt(WORDS).putInt(n.mod(r32).modInverse(r32).negate().intValue()); little(b, n); little(b, BigInteger.ONE.shiftLeft(64 * WORDS).mod(n)); b.putInt(k.getPublicExponent().intValue()); return b.array();
  }
  private static void little(ByteBuffer b, BigInteger v) { byte[] x = v.toByteArray(); for (int i = 0; i < 4 * WORDS; i++) b.put(i < x.length ? x[x.length - 1 - i] : 0); }
}
