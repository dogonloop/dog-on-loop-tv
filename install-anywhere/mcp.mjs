// The same for AI assistants: a small MCP server on standard input and output.
import readline from 'node:readline'
import { find, Tv, STEPS, Said } from './tv.mjs'
const where = { type: 'string', description: "The TV's address in the home network, like 192.168.1.20. find_tvs shows it." }
const TOOLS = [
  { name: 'find_tvs', description: 'Looks for Android TVs and Google TVs in the home network. "ready" means that debugging is on and Dog on Loop can be installed. If a TV is not ready or not there, give the person the steps in how_to_open_a_tv and look again afterwards.', inputSchema: { type: 'object', properties: {} }, annotations: { readOnlyHint: true } },
  { name: 'install_dog_on_loop', description: 'Installs or updates the Dog on Loop home screen on a TV and makes it the home screen. Ask the person first which TV it is and whether they want that. The TV may show the question "Allow debugging?": tell the person beforehand to tick "Always allow" with the remote and then choose "Allow" ("OK" on older TVs), not "Cancel". Takes 1 to 4 minutes; if it is still working, call install_progress. The old home screen stays on the TV and comes back by itself if something goes wrong.', inputSchema: { type: 'object', properties: { address: where, make_home_screen: { type: 'boolean', description: 'false: only install it as an app. Default true.' } }, required: ['address'] } },
  { name: 'install_progress', description: 'How far the running installation is, or how it ended.', inputSchema: { type: 'object', properties: {} }, annotations: { readOnlyHint: true } },
  { name: 'tv_status', description: 'Shows which TV it is, and whether Dog on Loop is installed and is its home screen.', inputSchema: { type: 'object', properties: { address: where }, required: ['address'] }, annotations: { readOnlyHint: true } },
  { name: 'remove_dog_on_loop', description: "Removes Dog on Loop with its settings and brings the TV's own home screen back. Only when the person asked for it.", inputSchema: { type: 'object', properties: { address: where }, required: ['address'] }, annotations: { destructiveHint: true } }
]
let job = null; const nap = ms => new Promise(r => setTimeout(r, ms)), state = () => job.end ? { ...job.end, steps: job.log } : { working: true, now: job.log.at(-1) || 'Connecting', hint: 'Call install_progress again in about 20 seconds.' }
async function call(name, a = {}) {
  if (name === 'find_tvs') return { tvs: await find(), how_to_open_a_tv: STEPS }
  if (name === 'install_progress') { if (!job) throw new Said('Nothing is being installed.'); for (let i = 0; i < 40 && !job.end; i++) await nap(500); return state() }
  if (name === 'install_dog_on_loop') {
    if (job && !job.end) throw new Said('An installation is already running. Call install_progress.'); const j = job = { log: [], end: null }; (async () => { let tv; try { tv = await Tv.open(a.address, s => { if (s !== j.log.at(-1)) j.log.push(s) }); j.end = await tv.install({ home: a.make_home_screen !== false }) } catch (e) { j.end = { error: e.message } } finally { tv?.close() } })(); for (let i = 0; i < 90 && !j.end; i++) await nap(500); return state()
  }
  if (name === 'tv_status' || name === 'remove_dog_on_loop') { if (job && !job.end) throw new Said('An installation is running. Call install_progress first.'); const tv = await Tv.open(a.address); try { return name === 'tv_status' ? await tv.status() : await tv.remove() } finally { tv.close() } }
  throw new Said(`There is no tool called ${name}`)
}
export async function serve() {
  const send = o => process.stdout.write(JSON.stringify({ jsonrpc: '2.0', ...o }) + '\n')
  for await (const line of readline.createInterface({ input: process.stdin })) {
    let m; try { m = JSON.parse(line) } catch { continue } if (m.id === undefined) continue
    if (m.method === 'initialize') send({ id: m.id, result: { protocolVersion: typeof m.params?.protocolVersion === 'string' ? m.params.protocolVersion : '2025-06-18', capabilities: { tools: {} }, serverInfo: { name: 'dog-on-loop-tv', version: '1.0.0' }, instructions: 'Puts the Dog on Loop home screen on an Android TV or Google TV. Start with find_tvs.' } })
    else if (m.method === 'ping') send({ id: m.id, result: {} }); else if (m.method === 'tools/list') send({ id: m.id, result: { tools: TOOLS } })
    else if (m.method === 'tools/call') call(m.params?.name, m.params?.arguments).then(r => send({ id: m.id, result: { content: [{ type: 'text', text: JSON.stringify(r, null, 1) }], isError: !!r.error } }), e => send({ id: m.id, result: { content: [{ type: 'text', text: e.message }], isError: true } }))
    else send({ id: m.id, error: { code: -32601, message: 'unknown method' } })
  }
  while (job && !job.end) await nap(500) // never leave a TV half done
  process.exit()
}
