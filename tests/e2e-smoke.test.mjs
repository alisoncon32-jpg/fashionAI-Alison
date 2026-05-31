import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { writeFileSync, mkdirSync } from 'node:fs';
import { setTimeout as delay } from 'node:timers/promises';

const port = 8090;
const base = `http://localhost:${port}`;
const server = spawn('./run.sh', {
  cwd: 'app/backend',
  env: { ...process.env, PORT: String(port) },
  detached: true,
  stdio: ['ignore', 'ignore', 'ignore']
});

async function waitForServer() {
  for (let i = 0; i < 30; i++) {
    try {
      const res = await fetch(`${base}/api/images`);
      if (res.ok) return;
    } catch {}
    await delay(300);
  }
  throw new Error('server did not start');
}

try {
  mkdirSync('tests/tmp', { recursive: true });
  const png = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADUlEQVR42mP8z8BQDwAFgwJ/l22nXwAAAABJRU5ErkJggg==', 'base64');
  writeFileSync('tests/tmp/street_embroidered_linen_blouse.png', png);

  await waitForServer();
  const form = new FormData();
  form.append('file', new Blob([png], { type: 'image/png' }), 'street_embroidered_linen_blouse.png');
  form.append('designer', 'Maya');
  form.append('capturedAt', '2026-05-31');
  form.append('continent', 'Europe');
  form.append('country', 'France');
  form.append('city', 'Paris');

  const upload = await fetch(`${base}/api/images`, { method: 'POST', body: form });
  assert.equal(upload.status, 201);
  const record = await upload.json();
  assert.equal(record.attributes.garmentType, 'Blouse');
  assert.equal(record.attributes.country, 'France');

  const annotate = await fetch(`${base}/api/images/${record.id}/annotations`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ tags: 'runway, neckline', notes: 'Strong embroidered neckline reference', observations: 'Good for resort board' })
  });
  assert.equal(annotate.status, 200);

  const filtered = await fetch(`${base}/api/images?country=France&year=2026&search=neckline`);
  const matches = await filtered.json();
  assert.equal(matches.length, 1);
  assert.equal(matches[0].designer, 'Maya');
  console.log('e2e-smoke.test.js passed');
} finally {
  try {
    process.kill(-server.pid, 'SIGTERM');
  } catch {}
}
