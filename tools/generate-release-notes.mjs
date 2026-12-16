#!/usr/bin/env node

import { execFileSync } from 'node:child_process';
import { writeFileSync } from 'node:fs';

const args = process.argv.slice(2);

function option(name) {
  const index = args.indexOf(name);
  return index >= 0 ? args[index + 1] : undefined;
}

const tag = option('--tag');
const fromOption = option('--from');
const toOption = option('--to');
const output = option('--output');

function git(gitArgs) {
  return execFileSync('git', gitArgs, {
    encoding: 'utf8',
    stdio: ['ignore', 'pipe', 'pipe'],
  }).trim();
}

function previousTag(ref) {
  try {
    return git(['describe', '--tags', '--abbrev=0', `${ref}^`]);
  } catch {
    return '';
  }
}

let fromRef = '';
let toRef = '';
if (tag) {
  toRef = tag;
  fromRef = previousTag(tag);
} else if (toOption) {
  fromRef = fromOption || '';
  toRef = toOption;
} else {
  console.error(
    'Usage: node tools/generate-release-notes.mjs ' +
      '--tag <tag> | --from <ref> --to <ref> [--output <file>]',
  );
  process.exit(1);
}

const range = fromRef ? `${fromRef}..${toRef}` : toRef;
let subjects;
try {
  subjects = git(['log', '--no-merges', '--pretty=format:%s', range]);
} catch {
  console.error(`Unable to read git history for range: ${range}`);
  process.exit(1);
}

const commitPattern = /^([a-zA-Z]+)(?:\(([^)]*)\))?!?:\s+(.+)$/;
const ignoredTypes = new Set(['docs', 'test', 'build', 'ci', 'chore']);
const categories = [
  ['feat', '新功能'],
  ['fix', '问题修复'],
  ['perf', '性能优化'],
  ['improvement', '体验优化'],
  ['other', '其他改动'],
];
const grouped = new Map(categories.map(([key]) => [key, []]));

for (const rawSubject of subjects.split(/\r?\n/)) {
  const subject = rawSubject.trim();
  if (!subject) continue;

  const match = commitPattern.exec(subject);
  if (!match) {
    grouped.get('other').push(subject);
    continue;
  }

  const type = match[1].toLowerCase();
  const message = match[3].trim();
  if (ignoredTypes.has(type)) continue;

  let key;
  if (type === 'feat') key = 'feat';
  else if (type === 'fix') key = 'fix';
  else if (type === 'perf') key = 'perf';
  else if (type === 'refactor' || type === 'style') key = 'improvement';
  else key = 'other';

  const entries = grouped.get(key);
  if (!entries.includes(message)) entries.push(message);
}

const lines = [];
for (const [key, heading] of categories) {
  const entries = grouped.get(key);
  if (entries.length === 0) continue;
  if (lines.length > 0) lines.push('');
  lines.push(`## ${heading}`, '');
  for (const entry of entries) lines.push(`- ${entry}`);
}

if (lines.length === 0) {
  lines.push('本版本未记录用户可见的功能或修复。');
}

const body = `${lines.join('\n')}\n`;
if (output) {
  writeFileSync(output, body, 'utf8');
} else {
  process.stdout.write(body);
}
