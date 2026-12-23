import { createServer, request } from 'node:http';
import { readFileSync } from 'node:fs';
import { pipeline } from 'node:stream';

const backend = process.env.TEST_BACKEND_URL || 'http://127.0.0.1:8080';
const panel = 'http://localhost:8792';
const assets = new Map([
  ['/', ['index.html', 'text/html']],
  ['/panel.js', ['panel.js', 'text/javascript']],
]);
const meeting = '/api/v1/meetings/[0-9a-f-]{36}';
const allowed = {
  GET: new RegExp('^' + meeting + '(?:/(?:events|participants|transcripts))?$','i'),
  POST: new RegExp('^(?:' + meeting + '/(?:agent/join|consent|collection|participants/me|end)|/api/v1/projects(?:/[0-9]+/meetings)?|/api/v1/auth/login)$','i'),
};

const server = createServer((incoming, outgoing) => {
  const url = new URL(incoming.url, panel);
  outgoing.setHeader('Cache-Control', 'no-store');
  outgoing.setHeader('Referrer-Policy', 'no-referrer');
  if (!['localhost:8792', '127.0.0.1:8792'].includes(incoming.headers.host)) {
    outgoing.writeHead(403).end();
    return;
  }

  const asset = assets.get(url.pathname);
  if (incoming.method === 'GET' && asset) {
    const [name, type] = asset;
    outgoing.writeHead(200, { 'Content-Type': type + '; charset=utf-8' })
      .end(readFileSync(new URL(name, import.meta.url)));
    return;
  }

  if (url.origin !== panel || !allowed[incoming.method]?.test(url.pathname)) {
    outgoing.writeHead(404).end();
    return;
  }
  if (incoming.method === 'POST' && !['http://localhost:8792', 'http://127.0.0.1:8792'].includes(incoming.headers.origin)) {
    outgoing.writeHead(403).end();
    return;
  }

  const target = new URL(url.pathname + url.search, backend);
  const headers = {};
  for (const name of ['authorization', 'accept', 'content-type', 'content-length']) {
    if (incoming.headers[name]) headers[name] = incoming.headers[name];
  }
  // OAuth 티켓 교환에서만 같은 localhost의 Spring 세션을 전달한다.
  if (url.pathname === '/api/v1/auth/login' && incoming.headers.cookie) {
    headers.cookie = incoming.headers.cookie;
  }
  const upstream = request(target, { method: incoming.method, headers }, (response) => {
    outgoing.writeHead(response.statusCode, {
      'Content-Type': response.headers['content-type'] ?? 'application/json',
      ...(response.headers['set-cookie'] && { 'Set-Cookie': response.headers['set-cookie'] }),
    });
    pipeline(response, outgoing, () => {});
  });
  upstream.on('error', () => {
    if (!outgoing.headersSent) {
      outgoing.writeHead(502, { 'Content-Type': 'text/plain; charset=utf-8' }).end('localhost:8080 Spring 연결 실패');
    } else {
      outgoing.destroy();
    }
  });
  outgoing.on('close', () => upstream.destroy());
  incoming.pipe(upstream);
});

server.listen(8792, '127.0.0.1', () => console.log(panel));
