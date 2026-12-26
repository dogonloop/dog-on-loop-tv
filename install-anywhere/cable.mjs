// Talks to an Android TV the way adb does, without adb: orders and files over the home network. The TV asks its owner once.
import net from 'node:net'; import crypto from 'node:crypto'; import fs from 'node:fs'; import path from 'node:path'; import os from 'node:os'
const [CNXN, AUTH, OPEN, OKAY, CLSE, WRTE, STLS] = [0x4e584e43, 0x48545541, 0x4e45504f, 0x59414b4f, 0x45534c43, 0x45545257, 0x534c5453]
export class Said extends Error {} // a sentence for the person
const HOME = path.join(os.homedir(), '.dog-on-loop-tv')

function key() {
  const f = path.join(HOME, 'key.pem'); if (fs.existsSync(f)) return crypto.createPrivateKey(fs.readFileSync(f)); fs.mkdirSync(HOME, { recursive: true, mode: 0o700 })
  const { privateKey } = crypto.generateKeyPairSync('rsa', { modulusLength: 2048 }); fs.writeFileSync(f, privateKey.export({ type: 'pkcs8', format: 'pem' }), { mode: 0o600 }); return privateKey
}
/** The public key the way Android's debugging service writes it. */
export function pack(k) {
  const n = BigInt('0x' + Buffer.from(crypto.createPublicKey(k).export({ format: 'jwk' }).n, 'base64url').toString('hex')), little = v => Buffer.from(v.toString(16).padStart(512, '0'), 'hex').reverse(), r32 = 1n << 32n
  let inv = 1n; for (let i = 0; i < 6; i++) inv = inv * (2n - n * inv) % r32; inv = (inv % r32 + r32) % r32; const b = Buffer.alloc(524); b.writeUInt32LE(64, 0); b.writeUInt32LE(Number((r32 - inv) % r32), 4); little(n).copy(b, 8); little((1n << 4096n) % n).copy(b, 264); b.writeUInt32LE(65537, 520); return b.toString('base64')
}
const sign = (k, token) => crypto.privateEncrypt({ key: k, padding: crypto.constants.RSA_PKCS1_PADDING }, Buffer.concat([Buffer.from('3021300906052b0e03021a05000414', 'hex'), token]))

export class Cable {
  #s; #in = Buffer.alloc(0); #wake = null; #end = null; #next = 1; #most = 4096
  static async open(host, port = 5555, asks = () => {}) { const c = new Cable(); try { await c.#connect(host, port); await c.#hello(asks); return c } catch (e) { c.close(); throw e } }
  #connect(host, port) {
    return new Promise((yes, no) => {
      const s = this.#s = net.connect({ host, port }), t = setTimeout(() => s.destroy(Object.assign(new Error('no answer'), { code: 'ETIMEDOUT' })), 5000); s.setNoDelay(true)
      s.on('connect', () => { clearTimeout(t); yes() }); s.on('data', d => { this.#in = this.#in.length ? Buffer.concat([this.#in, d]) : d; this.#wake?.() }); s.on('error', e => { this.#end = e; clearTimeout(t); no(e); this.#wake?.() }); s.on('close', () => { this.#end ??= new Error('the TV closed the connection'); this.#wake?.() })
    })
  }
  async #need(n, ms) { const until = Date.now() + ms; while (this.#in.length < n) { if (this.#end) throw this.#end; const left = until - Date.now(); if (left <= 0) throw Object.assign(new Error('the TV stopped answering'), { code: 'ETIMEDOUT' }); await new Promise(r => { const t = setTimeout(r, left); this.#wake = () => { clearTimeout(t); r() } }); this.#wake = null } const b = this.#in.subarray(0, n); this.#in = this.#in.subarray(n); return b }
  async #read(ms) { const h = await this.#need(24, ms), n = h.readUInt32LE(12); if (n > 1 << 20) throw new Error('odd answer'); return { cmd: h.readUInt32LE(0), a: h.readUInt32LE(4), b: h.readUInt32LE(8), data: Buffer.from(await this.#need(n, ms)) } }
  #send(cmd, a, b, d = Buffer.alloc(0)) { if (this.#end) throw this.#end; const h = Buffer.alloc(24); let sum = 0; for (const x of d) sum += x; h.writeUInt32LE(cmd, 0); h.writeUInt32LE(a, 4); h.writeUInt32LE(b, 8); h.writeUInt32LE(d.length, 12); h.writeUInt32LE(sum >>> 0, 16); h.writeUInt32LE((cmd ^ 0xffffffff) >>> 0, 20); this.#s.write(Buffer.concat([h, d])) }
  async #hello(asks) {
    const k = key(); this.#send(CNXN, 0x01000000, 1 << 18, Buffer.from('host::dogonloop\0')); let asked = false, signed = false
    try {
      for (let i = 0; i < 8; i++) {
        const m = await this.#read(asked ? 90_000 : 12_000); if (m.cmd === CNXN) { this.#most = Math.max(4096, Math.min(m.b, 1 << 18)); return } if (m.cmd === STLS) throw new Said('This door only opens with a pairing code. On the TV, turn on "USB debugging" (or "Network debugging") in the Developer options and use port 5555. If the TV only has "Wireless debugging", pair it with Google\'s adb first: adb pair, then adb connect.')
        if (m.cmd !== AUTH || m.a !== 1) continue; if (!signed) { signed = true; this.#send(AUTH, 2, 0, sign(k, m.data)) } else if (!asked) { asked = true; asks(); this.#send(AUTH, 3, 0, Buffer.from(pack(k) + ' DogOnLoop@computer\0')) }
      }
    } catch (e) { if (asked && !(e instanceof Said)) throw new Said('The TV did not get a yes. Run this again and when the TV asks, tick "Always allow" and then choose "Allow", not "Cancel".'); throw e }
    throw new Said('The TV did not allow it.')
  }
  shell(order, seconds = 40) { return this.#talk('shell:' + order, null, 0, seconds) }
  /** Sends a file into an order that reads it. */
  feed(order, file, percent = () => {}) { return this.#talk('exec:' + order, file, fs.statSync(file).size, 120, percent) }
  async #talk(what, file, size, seconds, percent) {
    const id = this.#next++, fd = file ? fs.openSync(file, 'r') : -1, out = []; let sent = 0, was = -1; this.#send(OPEN, id, 0, Buffer.from(what + '\0'))
    try {
      while (true) {
        const m = await this.#read((file && sent >= size ? 300 : seconds) * 1000); if (m.b !== id) continue
        if (m.cmd === OKAY) { if (!file || sent >= size) continue; const b = Buffer.alloc(Math.min(this.#most, size - sent)), n = fs.readSync(fd, b, 0, b.length, sent); if (n < b.length) throw new Error('file too short'); this.#send(WRTE, id, m.a, b); sent += n; const p = Math.floor(sent * 100 / size); if (p !== was) percent(was = p) }
        else if (m.cmd === WRTE) { out.push(m.data); this.#send(OKAY, id, m.a) } else if (m.cmd === CLSE) { this.#send(CLSE, id, m.a); const t = Buffer.concat(out).toString().replace(/\r/g, '').trim(); if (sent < size) throw new Error('stopped: ' + t); return t }
      }
    } finally { if (fd >= 0) fs.closeSync(fd) }
  }
  close() { this.#s?.destroy() }
}
