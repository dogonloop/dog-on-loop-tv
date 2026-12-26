// Finds TVs, puts Dog on Loop on one, and takes it off again. The TV's own home screen is only switched off, never deleted, and only after ours has opened and stayed open.
import net from 'node:net'; import dgram from 'node:dgram'; import os from 'node:os'; import fs from 'node:fs'; import path from 'node:path'; import crypto from 'node:crypto'
import { Cable, Said } from './cable.mjs'
export { Said }
const PKG = 'com.dogonloop.playerone', HOME = `${PKG}/${PKG}.HomeActivity`, EAR = `${PKG}/${PKG}.MusicListener`, MAIN = '-a android.intent.action.MAIN -c android.intent.category.HOME', STOCK = ['com.google.android.apps.tv.launcherx', 'com.google.android.tvlauncher', 'com.google.android.tungsten.setupwraith'], OTHER = ['com.google.android.leanbacklauncher', 'com.mitv.tvhome.atv', 'com.amazon.tv.launcher']
const DIR = path.join(os.homedir(), '.dog-on-loop-tv'), PLACE = process.env.DOL_PLACE || 'https://github.com/dogonloop/dog-on-loop-tv/releases/latest/download/', nap = ms => new Promise(r => setTimeout(r, ms))
export const STEPS = ['On the TV, open Settings, then About. On some TVs it is inside "Device preferences" or "System".', 'Go down to "Build" and press OK seven times. The TV says that you are a developer.', 'Go back, open "Developer options" and switch on "USB debugging". If you see "Network debugging" or "ADB debugging", switch that on too.', 'When the TV asks "Allow debugging?", tick "Always allow", then go to "Allow" ("OK" on older TVs), not "Cancel".']

// ---- finding them
const mine = () => Object.values(os.networkInterfaces()).flat().filter(a => a && a.family === 'IPv4' && !a.internal && /^(10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/.test(a.address))
export function address(s) { const m = /^\s*(\d{1,3}(?:\.\d{1,3}){3})(?::(\d{2,5}))?\s*$/.exec(s || ''); if (!m || !/^(10\.|127\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/.test(m[1])) throw new Said('That is not an address inside your home network. It looks like 192.168.1.20 and stands on the TV under Settings, Network, your Wi-Fi.'); return { host: m[1], port: +(m[2] || 5555) } }
const knock = (host, port, ms) => new Promise(r => { const s = net.connect({ host, port }), end = x => { s.destroy(); r(x) }; s.setTimeout(ms, () => end(false)); s.on('connect', () => end(true)); s.on('error', () => end(false)) })
/** Android TVs say their name on the Wi-Fi by themselves, even while debugging is off. */
function names(ms) {
  return new Promise(done => {
    const found = new Map(), socks = mine().map(a => {
      const s = dgram.createSocket({ type: 'udp4', reuseAddr: true }), q = Buffer.concat([Buffer.from([0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0]), ...['_androidtvremote2', '_tcp', 'local'].map(x => Buffer.concat([Buffer.from([x.length]), Buffer.from(x)])), Buffer.from([0, 0, 12, 0x80, 1])])
      s.on('message', (b, from) => { const i = b.indexOf('_androidtvremote2'); if (i < 0) return; for (let at = 12, n = b.readUInt16BE(4); n--;) { while (b[at]) at += b[at] + 1; at += 5 } try { for (let at = 12, k = 0, all = b.readUInt16BE(6) + b.readUInt16BE(8) + b.readUInt16BE(10); k < all; k++) { while (b[at]) { if (b[at] >= 192) { at++; break } at += b[at] + 1 } at++; const type = b.readUInt16BE(at), len = b.readUInt16BE(at + 8); at += 10; if (type === 12 && b[at] < 64) found.set(from.address, b.toString('utf8', at + 1, at + 1 + b[at])); at += len } } catch { /* not for us */ } })
      s.on('error', () => {}); s.bind(0, a.address, () => { try { s.setMulticastTTL(255); s.send(q, 5353, '224.0.0.251'); setTimeout(() => { try { s.send(q, 5353, '224.0.0.251') } catch {} }, 700) } catch {} }); return s
    }); setTimeout(() => { for (const s of socks) try { s.close() } catch {} done(found) }, ms)
  })
}
export async function find() {
  const own = new Set(mine().map(a => a.address)), nets = [...new Set(mine().map(a => a.address.replace(/\d+$/, '')))].slice(0, 4), told = names(2600), open = []
  const all = nets.flatMap(n => Array.from({ length: 254 }, (_, i) => n + (i + 1))).filter(a => !own.has(a)); await Promise.all(Array.from({ length: 96 }, async () => { while (all.length) { const a = all.shift(); if (await knock(a, 5555, 500)) open.push(a) } }))
  const n = await told; return [...new Set([...open, ...n.keys()])].map(a => ({ address: a, name: n.get(a) || '', ready: open.includes(a) })).sort((a, b) => b.ready - a.ready)
}

// ---- what was changed on which TV
const book = () => { try { return JSON.parse(fs.readFileSync(path.join(DIR, 'tvs.json'), 'utf8')) } catch { return {} } }
function note(id, change) { const b = book(); b[id] = { ...b[id], ...change }; fs.mkdirSync(DIR, { recursive: true }); fs.writeFileSync(path.join(DIR, 'tvs.json.new'), JSON.stringify(b, null, 1)); fs.renameSync(path.join(DIR, 'tvs.json.new'), path.join(DIR, 'tvs.json')); return b[id] }

export class Tv {
  user = '0'; sdk = 0; name = 'TV'; id = ''
  constructor(cable, tell) { this.c = cable; this.tell = tell }
  static async open(where, tell = () => {}) {
    const { host, port } = address(where); let c; try { c = await Cable.open(host, port, () => tell('Look at the TV: it asks "Allow debugging?". Tick "Always allow", then go to "Allow" ("OK" on older TVs), not "Cancel".')) } catch (e) { if (e instanceof Said) throw e; throw new Said(`No TV answers at ${host}. Is it on, in the same network, and is debugging switched on?`) }
    const t = new Tv(c, tell), v = await t.sh('getprop ro.build.version.sdk'); if (!/^\d+$/.test(v)) throw new Said('The TV gives no answer. Start it again and try once more.'); t.sdk = +v; t.name = `${await t.sh('getprop ro.product.manufacturer')} ${await t.sh('getprop ro.product.model')}`.trim(); t.android = await t.sh('getprop ro.build.version.release'); const u = await t.sh('am get-current-user'); if (/^\d+$/.test(u)) t.user = u; const s = await t.sh('getprop ro.serialno'); t.id = /^\S+$/.test(s) ? s : host; return t
  }
  sh(order, s) { return this.c.shell(order, s) } close() { this.c.close() }
  async has(p, how = '') { return `\n${await this.sh(`pm list packages ${how} --user ${this.user} ${p}`)}\n`.includes(`\npackage:${p}\n`) }
  async status() { const here = await this.has(PKG), version = here ? (/versionName=(\S+)/.exec(await this.sh(`dumpsys package ${PKG} | grep versionName`)) || [])[1] : null, r = await this.resolved(); return { tv: this.name, android: this.android, installed: here, version, is_home_screen: here ? this.sdk < 24 ? 'unknown' : ours(r) : false } }

  async install({ apk, home = true } = {}) {
    if (this.sdk < 23) throw new Said(`This TV has Android ${this.android}. Dog on Loop needs Android 6 or newer. Nothing was changed.`); if (!/android\.software\.leanback|android\.hardware\.type\.television/.test(await this.sh('pm list features'))) throw new Said('This is a phone or a tablet, not a TV. Nothing was changed.')
    const file = apk || await fetchApk(this.tell), off = []; this.was = await this.has(PKG); if (this.was) for (const p of new Set([...STOCK, ...OTHER, ...(book()[this.id]?.disabled || [])])) if (await this.has(p, '-d')) off.push(p); let open = false; if (off.length) await this.guard(off, 2700)
    try { await this.copy(file); this.tell('Setting it up'); await this.allow(); if (this.sdk >= 24) await this.sh(`cmd package compile -m speed -f ${PKG}`, 240); this.tell('Opening it on the TV'); open = await this.open(); if (!open) { await this.sh('input keyevent 3'); throw new Said("It was copied, but it doesn't stay open on this TV. The TV's own home screen is still there.") } await this.calm() } catch (e) { if (off.length) open ? await this.calm() : await this.back(off); throw e }
    let is = false; if (home) { this.tell('Making it the home screen'); is = await this.home() } return { tv: this.name, android: this.android, installed: true, is_home_screen: is, next: is ? 'The setup is on the TV now: name, city, apps. Debugging can be switched off again in the Developer options; that is safer.' : "It runs. The Home button still opens the TV's own home screen; Dog on Loop is in the list of apps." }
  }
  async copy(file) {
    const size = fs.statSync(file).size, free = room(await this.sh('df -k /data')), need = Math.round(size / 1e6 * (this.sdk < 24 ? 3 : 2)) + 200; if (free >= 0 && free < need) throw new Said(`The TV has only ${free} MB of free space, and ${need} MB are needed. Remove an app you don't use. Nothing was changed.`)
    const m = /\[(\d+)]/.exec(await this.sh(`pm install-create -r -S ${size}`)); if (!m) throw new Said("The TV doesn't accept new apps right now. Start it again and try once more."); let a = await this.c.feed(`pm install-write -S ${size} ${m[1]} base.apk -`, file, p => { if (p % 10 === 0) this.tell(`Copying it to the TV: ${p} %`) })
    if (!a.includes('Success')) { await this.sh(`pm install-abandon ${m[1]}`); throw new Said(why(a)) } a = await this.sh(`pm install-commit ${m[1]}`, 300); if (a.includes('VERSION_DOWNGRADE')) { this.tell('The TV already has a newer version. I keep that one.'); return } if (!a.includes('Success') || !await this.has(PKG)) throw new Said(why(a))
  }
  async allow() {
    if (this.sdk >= 26) await this.sh(`cmd notification allow_listener ${EAR}`); const now = await this.sh('settings get secure enabled_notification_listeners'); if (!now.includes(PKG) && this.sdk < 27) await this.sh(`settings put secure enabled_notification_listeners '${!now || now === 'null' ? '' : now + ':'}${EAR}'`); if (!this.was && !book()[this.id]?.saver) note(this.id, { name: this.name, saver: await this.sh('settings get secure screensaver_enabled'), timeout: await this.sh('settings get system screen_off_timeout') })
    await this.sh(`pm grant ${PKG} android.permission.WRITE_SECURE_SETTINGS`); await this.sh(`appops set ${PKG} WRITE_SETTINGS allow`); if (this.sdk >= 26) await this.sh(`appops set ${PKG} REQUEST_INSTALL_PACKAGES allow`); if (this.sdk >= 29) await this.sh(`appops set ${PKG} SYSTEM_ALERT_WINDOW allow`)
  }
  async home() {
    let was = await this.resolved(), f = await this.button(); if (ours(f)) return true; if (!was.includes('/') || was.startsWith('android') || ours(was)) was = ''; const mine = [], old = book()[this.id]?.disabled || []; note(this.id, { home: book()[this.id]?.home || was })
    try {
      if (this.sdk >= 24) await this.sh(`cmd package set-home-activity --user ${this.user} ${HOME}`); f = await this.button()
      while (!ours(f)) {
        const p = await this.next(f, mine); if (!p) throw new Error(`Home opens ${f}`); if (p === STOCK[2] && !mine.length && !await this.has(STOCK[0])) throw new Error('only the setup app')
        mine.push(p); note(this.id, { disabled: [...new Set([...old, ...mine])] }); await this.guard(mine, 180); await this.sh(`pm disable-user --user ${this.user} ${p}`); if (!await this.has(p, '-d')) throw new Error(`stays on: ${p}`); if (!await this.open()) throw new Error('did not stay open'); f = await this.button()
      } await this.calm(); for (const p of mine) if (!await this.has(p, '-d')) throw new Error(`came back: ${p}`); return true
    } catch (e) { this.tell(`This TV keeps its own home screen (${e.message}). Everything is put back.`); await this.back(mine, was); note(this.id, { disabled: old }); await this.open(); return false }
  }
  /** The home screen that is in the way: the one the Home button opens, whatever its maker calls it. */
  async next(f, mine) { const g = f.includes('/') ? f.split('/')[0] : ''; let any = null; for (const x of STOCK) if (!mine.includes(x) && await this.has(x, '-e')) { if (g === x) return x; any ??= x } return g && !mine.includes(g) && g !== 'android' && !/settings|provision|setup/.test(g) && await this.has(g, '-s') ? g : any }
  async remove() {
    if (!await this.has(PKG)) throw new Said('Dog on Loop is not on this TV.'); const n = book()[this.id] || {}, off = []; for (const p of new Set([...(n.disabled || []), ...STOCK, ...OTHER])) if (await this.has(p, '-d')) off.push(p); this.tell("Switching the TV's own home screen on"); await this.back(off, n.home)
    const others = this.sdk < 24 ? ['?'] : (await this.sh(`cmd package query-activities --brief ${MAIN}`)).split('\n').filter(l => /^\s*[\w.]+\/[\w.$]+\s*$/.test(l) && !/FallbackHome|setupwraith/.test(l) && !l.includes(PKG)); if (!others.length) throw new Said('I see no other home screen on this TV, so I leave Dog on Loop: without it the Home button would do nothing.')
    const itself = (await this.sh(`am broadcast -n ${PKG}/.Known --es leave 1`)).includes('result=1'); if (itself) await nap(800); else if (/^\d+$/.test(n.saver || '')) await this.sh(`settings put secure screensaver_enabled ${n.saver}`); if (!itself && /^\d+$/.test(n.timeout || '')) await this.sh(`settings put system screen_off_timeout ${n.timeout}`); this.tell('Removing Dog on Loop'); await this.sh(`pm uninstall ${PKG}`, 90); if (await this.has(PKG)) throw new Said('The TV did not remove it. Start it again and try once more.'); await this.sh('input keyevent 3'); const b = book(); delete b[this.id]; fs.writeFileSync(path.join(DIR, 'tvs.json'), JSON.stringify(b, null, 1)); return { tv: this.name, removed: true, home_screen: await this.resolved() }
  }
  async back(these, was) { for (const p of these) { await this.sh(`pm enable --user ${this.user} ${p}`); if (!await this.has(p, '-e')) await this.sh(`pm enable ${p}`) } if (was && this.sdk >= 24) await this.sh(`cmd package set-home-activity --user ${this.user} ${was}`); await this.calm() }
  /** If this computer or the Wi-Fi drops out, the TV brings its own home screen back by itself. */
  async guard(these, s) { const f = `/data/local/tmp/dol-${crypto.randomBytes(4).toString('hex')}`, on = these.map(p => `pm enable --user ${this.user} ${p};`).join(' '); await this.sh(`nohup $(which setsid) sh -c 'echo on > ${f}; sleep ${s}; [ -e ${f} ] && { rm -f ${f}; ${on} }' </dev/null >/dev/null 2>&1 & sleep 1; ls ${f}`); if (await this.sh(`ls ${f}`) !== f) throw new Error('no safety timer') }
  calm() { return this.sh('rm -f /data/local/tmp/dol-*') }
  async front() { let best = ''; for (const l of (await this.sh('dumpsys activity activities | grep -i resumedactivity')).split('\n')) { const m = /([\w.]+)\/([\w.$]+)/.exec(l); if (m && (!best || l.includes('topResumed'))) best = `${m[1]}/${m[2]}` } return best }
  async open() { await this.sh('input keyevent 224'); await this.sh(`am start -n ${HOME}`); for (let i = 0; i < 8; i++) { await nap(2500); if (!ours(await this.front())) continue; const a = await this.number(); await nap(4000); if (ours(await this.front()) && a === await this.number()) return true } return false }
  /** The number of the running app. Old TVs have no way to ask for just one. */
  async number() { return this.sdk < 26 ? (/^\S+\s+(\d+)/.exec(await this.sh(`ps | grep ${PKG}`)) || [])[1] : this.sh(`pidof ${PKG}`) }
  async resolved() { if (this.sdk < 24) return ''; return (await this.sh(`cmd package resolve-activity --brief ${MAIN}`)).split('\n').map(l => l.trim()).filter(l => /^[\w.]+\/[\w.$]+$/.test(l)).pop() || '' }
  async button() {
    if (this.sdk >= 24) { const r = await this.resolved(); if (r.includes('/') && !ours(r)) return r; if (ours(r)) { await this.sh(`am start -n ${HOME}`); await nap(1000); await this.sh('input keyevent 3'); await nap(2500); let f = await this.front(); if (!f) { await nap(2500); f = await this.front() } return f } }
    await this.sh('am start -a android.settings.SETTINGS'); await nap(3000); await this.sh('input keyevent 3'); await nap(3500); let f = await this.front(); if (!f) { await nap(3500); f = await this.front() } return f
  }
}
const ours = f => f === `${PKG}/.HomeActivity` || f === HOME
const why = s => /UPDATE_INCOMPATIBLE|signatures do not match/.test(s) ? 'Another version of Dog on Loop, made by someone else, is on this TV. Remove it there first.' : /INSUFFICIENT_STORAGE|not enough space/.test(s) ? "The TV has too little free space. Remove an app you don't use." : /USER_RESTRICTED|VERIFICATION_FAILURE|ABORTED|REJECTED/.test(s) ? 'The TV refused the app. If it shows a question, choose "Install anyway", then try again.' : `The TV didn't take the app (${(/INSTALL_\w+/.exec(s) || ['no reason given'])[0]}). Start the TV again and try once more.`
export function room(s) { const l = s.trim().split('\n'); if (l.length < 2) return -1; const h = l[0].trim().split(/\s+/), v = l.slice(1).join(' ').trim().split(/\s+/), i = h.findLastIndex(x => /^(Available|Avail|Free)$/.test(x)), m = /^([\d.]+)([KMGT]?)$/.exec(v[i] || ''); return m ? Math.floor(m[1] * { '': 1 / 1024, K: 1 / 1024, M: 1, G: 1024, T: 1048576 }[m[2]]) : -1 }
export async function fetchApk(tell = () => {}) {
  let o; try { const r = await fetch(PLACE + 'version.json'); if (!r.ok) throw new Error(r.status); o = await r.json() } catch { throw new Said("I can't reach the download. Check the internet and try again. Nothing was changed on the TV.") } fs.mkdirSync(DIR, { recursive: true })
  const f = path.join(DIR, `tv-${+o.code}.apk`), sum = b => crypto.createHash('sha256').update(b).digest('hex'); if (fs.existsSync(f) && sum(fs.readFileSync(f)) === o.sha256) return f; tell(`Getting Dog on Loop ${o.name} (${Math.round(o.size / 1e6)} MB)`); const b = Buffer.from(await (await fetch(PLACE + path.basename(o.apk))).arrayBuffer()); if (sum(b) !== o.sha256) throw new Said('The download was damaged, so I threw it away. Try again.'); for (const x of fs.readdirSync(DIR)) if (/^tv-\d+\.apk$/.test(x)) fs.unlinkSync(path.join(DIR, x)); fs.writeFileSync(f, b); return f
}
