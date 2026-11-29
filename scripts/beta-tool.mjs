#!/usr/bin/env node
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';

const [, , cmd, arg1, arg2, arg3] = process.argv;

function sha256(value) {
  return crypto.createHash('sha256').update(String(value)).digest('hex');
}

function readManifest(manifestPath) {
  return fs.existsSync(manifestPath)
    ? JSON.parse(fs.readFileSync(manifestPath, 'utf8'))
    : { schemaVersion: 1, testers: {} };
}

function writeManifest(manifestPath, data) {
  fs.writeFileSync(manifestPath, JSON.stringify(data, null, 2) + '\n');
}

const manifestPath = path.resolve(process.cwd(), 'beta-access.json');

if (cmd === 'hash' && arg1) {
  console.log(sha256(arg1));
  process.exit(0);
}

if (cmd === 'set' && arg1 && arg2) {
  const email = arg1.trim().toLowerCase();
  const password = arg2;
  const days = Number(arg3 || 30);
  const data = readManifest(manifestPath);
  data.testers = data.testers || {};
  if (Array.isArray(data.revokedEmails)) {
    data.revokedEmails = data.revokedEmails.filter((e) => String(e).trim().toLowerCase() !== email);
    if (data.revokedEmails.length === 0) delete data.revokedEmails;
  }
  data.testers[email] = {
    passSha256: sha256(password),
    active: true,
    expiresAt: new Date(Date.now() + days * 86400_000).toISOString(),
    note: `Updated ${new Date().toISOString()}`
  };
  writeManifest(manifestPath, data);
  console.log(`Updated ${email} in beta-access.json (active=true, days=${days}).`);
  process.exit(0);
}

if (cmd === 'block' && arg1) {
  const email = arg1.trim().toLowerCase();
  const reason = arg2 || 'Доступ отозван администратором';
  const data = readManifest(manifestPath);
  data.testers = data.testers || {};
  if (data.testers[email]) {
    data.testers[email].active = false;
    data.testers[email].reason = reason;
  } else {
    data.revokedEmails = Array.from(new Set([...(data.revokedEmails || []), email]));
  }
  writeManifest(manifestPath, data);
  console.log(`Blocked ${email} in beta-access.json.`);
  process.exit(0);
}

if (cmd === 'remove' && arg1) {
  const email = arg1.trim().toLowerCase();
  const data = readManifest(manifestPath);
  if (data.testers && data.testers[email]) {
    delete data.testers[email];
  }
  if (Array.isArray(data.revokedEmails)) {
    data.revokedEmails = data.revokedEmails.filter((e) => String(e).trim().toLowerCase() !== email);
    if (data.revokedEmails.length === 0) delete data.revokedEmails;
  }
  writeManifest(manifestPath, data);
  console.log(`Removed ${email} from beta-access.json.`);
  process.exit(0);
}

if (cmd === 'list') {
  const data = readManifest(manifestPath);
  console.log(JSON.stringify(data, null, 2));
  process.exit(0);
}

console.log(`Usage:
  node scripts/beta-tool.mjs hash "<password>"
  node scripts/beta-tool.mjs set "<email>" "<password>" [days=30]
  node scripts/beta-tool.mjs block "<email>" ["reason"]
  node scripts/beta-tool.mjs remove "<email>"
  node scripts/beta-tool.mjs list`);
