// Lucky build tool. One command runs every stage and organizes the results in dist/.
//
//   npm run build                       all stages for examples/lucky.lky
//   npm run build -- --program=examples/midterm.lky
//   node scripts/build.mjs <step> [--program=file.lky] [--out=dist]
//
// Steps: compile, interpret, transpile, wasm, web, all. Only Java and Node.js are needed.
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { runLucky } from '../web/lucky-host.js';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const CLASSES = path.join(ROOT, 'build', 'classes');
// Marks a folder created by this tool, so clean() may delete it.
const MARKER = '.lucky-build';
const USAGE = 'Usage: node scripts/build.mjs <compile|interpret|transpile|wasm|web|all> [--program=file.lky] [--out=dist]';

class BuildError extends Error {}

// Order matters: "all" runs the steps in this order.
const STEPS = { compile, interpret, transpile, wasm, web };

async function main(args) {
  const step = args[0];
  const option = (name, fallback) => {
    const prefix = `--${name}=`;
    return args.find((arg) => arg.startsWith(prefix))?.slice(prefix.length) ?? fallback;
  };
  const options = {
    program: path.resolve(option('program', path.join(ROOT, 'examples', 'lucky.lky'))),
    out: path.resolve(option('out', path.join(ROOT, 'dist'))),
  };
  options.name = path.basename(options.program, '.lky');

  if (step === 'all') {
    clean(options.out);
    for (const runStep of Object.values(STEPS)) await runStep(options);
    summary(options.out);
  } else if (STEPS[step]) {
    fs.mkdirSync(options.out, { recursive: true });
    await STEPS[step](options);
  } else {
    throw new BuildError(USAGE);
  }
}

/** Deletes the previous result, but only a folder this tool created. */
function clean(out) {
  if (fs.existsSync(out)) {
    const isEmpty = fs.readdirSync(out).length === 0;
    if (!isEmpty && !fs.existsSync(path.join(out, MARKER))) {
      throw new BuildError(`Error: ${out} was not created by the Lucky build, so it will not be deleted.`);
    }
    fs.rmSync(out, { recursive: true, force: true });
  }
  fs.mkdirSync(out, { recursive: true });
  fs.writeFileSync(path.join(out, MARKER), 'Created by scripts/build.mjs. Deleted and rebuilt by "npm run build".\n');
}

function compile() {
  title('Compile the Java sources');
  const sources = fs.readdirSync(path.join(ROOT, 'src', 'main', 'java'), { recursive: true })
    .filter((file) => file.endsWith('.java'))
    .map((file) => path.join(ROOT, 'src', 'main', 'java', file));
  run('javac', ['-encoding', 'UTF-8', '-d', CLASSES, ...sources]);
  console.log(`${sources.length} Java files compiled to build/classes`);
}

function interpret({ program, out }) {
  title(`Interpret ${path.relative(ROOT, program)}`);
  const result = run('java', ['-cp', CLASSES, 'lucky.Lucky', program], { capture: true });
  write(out, 'interpreter/output.txt', result.stdout);
  write(out, 'interpreter/trace.txt', result.stderr);
  process.stdout.write(result.stdout);
  console.log(`Trace: ${result.stderr.split('\n').filter(Boolean).length} lines in interpreter/trace.txt`);
}

function transpile({ program, out, name }) {
  title('Generate the transpiled code');
  transpileTo('c', [], program, out, `c/${name}.c`);
  transpileTo('c', ['--optimize'], program, out, `c/${name}-optimized.c`);
  transpileTo('asm', [], program, out, `assembly/${name}.s`);
}

/** Generates the WebAssembly files and runs them with Node.js to show the result. */
async function wasm({ program, out }) {
  title('Generate and run WebAssembly');
  transpileTo('wat', [], program, out, 'web/program.wat');
  const file = transpileTo('wasm', [], program, out, 'web/program.wasm');
  const lines = [];
  await runLucky(fs.readFileSync(file), (line) => lines.push(line));
  console.log(lines.join('\n'));

  const interpreted = path.join(out, 'interpreter', 'output.txt');
  if (fs.existsSync(interpreted)) {
    const matches = fs.readFileSync(interpreted, 'utf8').split(/\r?\n/).filter(Boolean).join('\n') === lines.join('\n');
    if (!matches) throw new BuildError('Error: WebAssembly output differs from the interpreter.');
    console.log('WebAssembly output matches the interpreter.');
  }
}

function web({ out }) {
  title('Copy the browser page');
  fs.mkdirSync(path.join(out, 'web'), { recursive: true });
  for (const file of ['index.html', 'lucky-host.js']) {
    fs.copyFileSync(path.join(ROOT, 'web', file), path.join(out, 'web', file));
  }
  console.log('Open it with: npm run serve');
}

function transpileTo(target, flags, program, out, relative) {
  const file = path.join(out, relative);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  run('java', ['-cp', CLASSES, 'lucky.Transpile', `--target=${target}`, ...flags, program, file], { capture: true });
  console.log(`${relative} (${fs.statSync(file).size} bytes)`);
  return file;
}

function write(out, relative, content) {
  const file = path.join(out, relative);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, content);
}

function run(command, args, { capture = false } = {}) {
  const result = spawnSync(command, args, { cwd: ROOT, encoding: 'utf8', stdio: capture ? 'pipe' : 'inherit' });
  if (result.error) throw new BuildError(`Error: could not run ${command} (${result.error.message}). Is it on PATH?`);
  if (result.status !== 0) {
    if (capture) process.stderr.write(result.stderr);
    if (command === 'java' && !fs.existsSync(path.join(CLASSES, 'lucky', 'Lucky.class'))) {
      throw new BuildError('Error: the Java classes are missing. Run "npm run compile" first.');
    }
    throw new BuildError(`Error: ${command} failed with exit code ${result.status}.`);
  }
  return result;
}

function summary(out) {
  title(`Result in ${path.relative(ROOT, out) || out}`);
  const files = fs.readdirSync(out, { recursive: true })
    .filter((file) => fs.statSync(path.join(out, file)).isFile() && file !== MARKER)
    .sort();
  for (const file of files) console.log(`  ${file.replaceAll('\\', '/')}`);
}

function title(text) {
  console.log(`\n== ${text}`);
}

try {
  await main(process.argv.slice(2));
} catch (error) {
  if (!(error instanceof BuildError)) throw error;
  console.error(error.message);
  process.exitCode = 1;
}
