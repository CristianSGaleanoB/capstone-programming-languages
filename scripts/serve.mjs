// Serves the built page so the browser can load the .wasm module: npm run serve
// Browsers block modules and fetch from file://, so the page needs a local server.
//   node scripts/serve.mjs [folder] [port]      defaults: dist/web 8000
import { createServer } from 'node:http';
import { readFile } from 'node:fs/promises';
import path from 'node:path';

const root = path.resolve(process.argv[2] ?? 'dist/web');
const port = Number(process.argv[3] ?? 8000);

// The browser only runs a module or a .wasm file when the server sends the right type.
const TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.wasm': 'application/wasm',
  '.wat': 'text/plain; charset=utf-8',
};

createServer(async (request, response) => {
  try {
    const route = decodeURIComponent(new URL(request.url, 'http://localhost').pathname);
    const file = path.join(root, route.endsWith('/') ? `${route}index.html` : route);
    // Rejects paths such as /../ that would leave the served folder.
    if (!file.startsWith(root + path.sep)) throw new Error('Outside the served folder');
    const body = await readFile(file);
    response.writeHead(200, { 'Content-Type': TYPES[path.extname(file)] ?? 'application/octet-stream' });
    response.end(body);
  } catch {
    response.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
    response.end('Not found');
  }
}).listen(port, '127.0.0.1', () => {
  console.log(`Serving ${root} at http://localhost:${port}/ (Ctrl+C to stop)`);
});
