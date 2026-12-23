import { spawn } from 'node:child_process';
import { existsSync, readFileSync } from 'node:fs';
import { createServer } from 'node:net';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { parseEnv } from 'node:util';

const backendDir = fileURLToPath(new URL('../../', import.meta.url));
const botDir = fileURLToPath(new URL('../../../moa_meeting_bot/', import.meta.url));
const botEnvPath = join(botDir, '.env');
const jar = join(backendDir, 'build', 'libs', 'backend-0.0.1-SNAPSHOT.jar');
const botEnv = { ...parseEnv(readFileSync(botEnvPath, 'utf8')), ...process.env };
const serviceToken = botEnv.INTERNAL_SERVICE_TOKEN?.trim();
if (!serviceToken || !botEnv.STT_API_KEY?.trim()) {
  throw new Error('봇 .env에 INTERNAL_SERVICE_TOKEN과 STT_API_KEY가 필요합니다.');
}
if (!existsSync(jar)) throw new Error('백엔드에서 먼저 gradlew bootJar를 실행해 주세요.');

const backendPort = Number(process.env.TEST_BACKEND_PORT || 8080);
const botPort = Number(process.env.TEST_BOT_PORT || 3001);
const backendUrl = 'http://127.0.0.1:' + backendPort;
const botUrl = 'http://127.0.0.1:' + botPort;
for (const port of [backendPort, botPort, 8792]) {
  await new Promise((resolve, reject) => {
    const probe = createServer().once('error', () => reject(new Error(port + ' 포트를 사용하는 서버가 있습니다.')));
    probe.listen(port, () => probe.close(resolve));
  });
}

const java = process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', 'java') : 'java';
const children = [];
let stopping = false;

function stop() {
  if (stopping) return;
  stopping = true;
  for (const child of children) child.kill();
}

function launch(program, args, cwd, env) {
  const child = spawn(program, args, { cwd, env, stdio: 'inherit', windowsHide: true });
  children.push(child);
  child.on('error', (error) => {
    console.error(program + ' 실행 실패:', error.message);
    process.exitCode = 1;
    stop();
  });
  child.on('exit', (code) => {
    if (!stopping) {
      console.error(program + ' 종료:', code);
      process.exitCode = 1;
      stop();
    }
  });
}

process.on('SIGINT', stop);
process.on('SIGTERM', stop);
launch(java, ['-jar', jar], backendDir, {
  ...process.env,
  SPRING_PROFILES_ACTIVE: 'local',
  SERVER_ADDRESS: '127.0.0.1',
  SERVER_PORT: String(backendPort),
  SPRING_APPLICATION_JSON: JSON.stringify({
    'moa.agent.service-token': serviceToken,
    'moa.agent.bot-url': botUrl,
    'moa.auth.frontend-redirect-uri': 'http://localhost:8792/',
  }),
});
launch(process.execPath, ['src/index.js'], botDir, {
  ...botEnv,
  INTERNAL_SERVICE_TOKEN: serviceToken,
  BOT_DRY_RUN: '0',
  BOT_HOST: '127.0.0.1',
  BOT_PORT: String(botPort),
  BACKEND_URL: backendUrl,
});
launch(process.execPath, [fileURLToPath(new URL('./server.mjs', import.meta.url))], backendDir, {
  ...process.env, TEST_BACKEND_URL: backendUrl,
});
