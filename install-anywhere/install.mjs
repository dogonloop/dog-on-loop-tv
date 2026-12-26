#!/usr/bin/env node
// Dog on Loop on your TV, from any computer:   npx github:dogonloop/dog-on-loop-tv
import readline from 'node:readline/promises'
import { find, Tv, STEPS, Said } from './tv.mjs'
const a = process.argv.slice(2), flag = n => { const i = a.indexOf(n); return i < 0 ? null : a.splice(i, 2)[1] }, on = n => { const i = a.indexOf(n); return i >= 0 && !!a.splice(i, 1) }
if (on('--mcp')) await (await import('./mcp.mjs')).serve(); else {
  const help = on('--help') || on('-h'), json = on('--json'), apk = flag('--apk'), guest = on('--not-home'), what = ['find', 'install', 'status', 'remove'].includes(a[0]) ? a.shift() : 'install', say = s => (json ? console.error : console.log)(s), out = o => console.log(json ? JSON.stringify(o) : Object.entries(o).map(([k, v]) => `  ${k.replaceAll('_', ' ')}: ${v === true ? 'yes' : v === false ? 'no' : v}`).join('\n')); let tv, rl
  try {
    if (help) console.log(`Puts the Dog on Loop home screen on an Android TV or Google TV.\n\n  install [address]   finds your TV and installs it (the default)\n  find                shows the TVs in your network\n  status <address>    what is on that TV\n  remove <address>    takes it off, and the TV's own home screen comes back\n\n  --not-home          install it without making it the home screen\n  --json              answers for programs and AI assistants\n  --mcp               runs as an MCP server for AI assistants`)
    else if (what === 'find') { say('Looking for TVs in your network...'); const l = await find(); if (json) console.log(JSON.stringify({ tvs: l, how_to_open_a_tv: STEPS })); else { for (const t of l) console.log(`  ${t.address}  ${t.name || 'A device'}  ${t.ready ? 'ready' : 'debugging is off'}`); if (!l.some(t => t.ready)) console.log('\nNo TV is open yet. On the TV:\n' + STEPS.map((s, i) => `  ${i + 1}. ${s}`).join('\n')) } }
    else {
      let where = a[0]; if (!where) {
        say('Looking for your TV...'); let l = await find(); if (!l.some(t => t.ready)) { say('\nNo TV is open yet. On the TV:\n' + STEPS.map((s, i) => `  ${i + 1}. ${s}`).join('\n') + '\n\nI keep looking. Stop me with Ctrl+C.'); for (let i = 0; i < 90 && !l.some(t => t.ready); i++) { await new Promise(r => setTimeout(r, 4000)); l = await find() } }
        l = l.filter(t => t.ready); if (!l.length) throw new Said('No TV found.'); if (l.length === 1 && l[0].name) where = l[0].address; else { if (!process.stdin.isTTY) throw new Said('Say which one: ' + l.map(t => `${t.address} ${t.name}`).join(', ')); l.forEach((t, i) => console.log(`  ${i + 1}  ${t.name || 'A device'}  ${t.address}`)); rl = readline.createInterface({ input: process.stdin, output: process.stdout }); where = l[+(await rl.question('Which one is your TV? Number: ')) - 1]?.address; if (!where) throw new Said('Stopped. Nothing was changed.') }
      }
      let was = ''; tv = await Tv.open(where, s => { if (s !== was) say(was = s) }); say(`Connected to ${tv.name}, Android ${tv.android}`); out(what === 'status' ? await tv.status() : what === 'remove' ? await tv.remove() : await tv.install({ apk, home: !guest }))
    }
  } catch (e) { if (json) console.log(JSON.stringify({ error: e.message })); else console.error(e instanceof Said ? e.message : `Something unexpected went wrong: ${e.message}. Run it again; that is safe.`); process.exitCode = 1 } finally { tv?.close(); rl?.close() }
}
