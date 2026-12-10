// Runs a Lucky .wasm file with Node: node scripts/run-wasm.mjs dist/web/program.wasm
// Node uses V8, the same WebAssembly engine as Chrome. The tests use this script.
import { readFile } from 'node:fs/promises';
import { LuckyError, runLucky } from '../web/lucky-host.js';

const file = process.argv[2];
if (!file) {
  console.error('Usage: node scripts/run-wasm.mjs <program.wasm>');
  process.exit(1);
}

try {
  await runLucky(await readFile(file), (line) => console.log(line));
} catch (error) {
  if (!(error instanceof LuckyError)) throw error;
  console.error(error.message);
  process.exitCode = 1;
}
