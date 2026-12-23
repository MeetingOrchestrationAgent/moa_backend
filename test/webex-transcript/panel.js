const el = (id) => document.getElementById(id);
let token = '';
let room = '';
let connection;
let connected = false;
let detail;
const people = new Map();
const transcripts = new Map();
const live = new Set();

async function request(path, { method = 'GET', body, signal, sse } = {}) {
  const headers = { Accept: sse ? 'text/event-stream' : 'application/json' };
  if (token) headers.Authorization = 'Bearer ' + token;
  if (body) headers['Content-Type'] = 'application/json';
  const response = await fetch(path, { method, headers, signal, body: body && JSON.stringify(body) });
  if (!response.ok) {
    const raw = await response.text();
    let code;
    try { code = JSON.parse(raw).code; } catch { code = raw; }
    throw new Error([response.status, code].filter(Boolean).join(' · '));
  }
  return sse ? response : response.json();
}

function roomPath(path = '') {
  return '/api/v1/meetings/' + encodeURIComponent(room) + path;
}

function render() {
  el('auth').textContent = token ? '· 로그인 토큰 적용됨' : '';
  if (room) {
    el('connection').textContent = [connected ? 'SSE 연결됨' : 'SSE 연결 대기',
      detail?.agentStatus, detail?.collectionStatus,
      detail && (detail.consentSatisfied ? '수집 동의 완료' : '수집 동의 대기')].filter(Boolean).join(' · ');
  }
  const rows = [...transcripts.values()].sort((a, b) => Date.parse(a.startedAt) - Date.parse(b.startedAt) || a.seq - b.seq);
  el('segments').replaceChildren(...rows.map((segment) => {
    const row = document.createElement('article');
    const meta = document.createElement('small');
    const text = document.createElement('p');
    const name = people.get(segment.speakerParticipantId) ?? segment.speakerDisplayName
      ?? (segment.speakerParticipantId ? '참가자 #' + segment.speakerParticipantId : '화자 미상');
    meta.textContent = [segment.startedAt && new Date(segment.startedAt).toLocaleTimeString(), name,
      segment.speakerStatus, live.has(segment.segmentId) ? '실시간 SSE' : 'DB 조회'].filter(Boolean).join(' · ');
    text.textContent = segment.text ?? segment.transcriptStatus;
    row.append(meta, text);
    return row;
  }));
}

async function updateRoom(signal) {
  const loaded = await request(roomPath(), { signal });
  if (signal?.aborted) return;
  detail = loaded;
  render();
}

async function readPages(path, target, signal) {
  let cursor;
  do {
    const params = new URLSearchParams({ size: '100' });
    if (cursor) params.set('cursor', cursor);
    const page = await request(roomPath(path) + '?' + params, { signal });
    if (signal?.aborted) return;
    for (const item of page.items) target(item);
    cursor = page.nextCursor;
  } while (cursor);
  render();
}

function loadPeople(signal) {
  return readPages('/participants', (person) => people.set(person.participantId, person.name), signal);
}

function loadTranscripts(signal) {
  return readPages('/transcripts', (segment) => {
    const speakerDisplayName = transcripts.get(segment.segmentId)?.speakerDisplayName;
    if (speakerDisplayName && live.has(segment.segmentId)) {
      segment.speakerDisplayName = speakerDisplayName;
    }
    transcripts.set(segment.segmentId, segment);
  }, signal);
}

async function readEvents(signal) {
  const response = await request(roomPath('/events'), { signal, sse: true });
  if (!response.headers.get('content-type')?.includes('text/event-stream')) {
    throw new Error('Spring에서 SSE 응답을 받지 못했습니다.');
  }
  const stream = response.body.pipeThrough(new TextDecoderStream());
  let pending = '';
  for await (const chunk of stream) {
    pending += chunk;
    let boundary;
    while ((boundary = /\r?\n\r?\n/.exec(pending))) {
      const block = pending.slice(0, boundary.index);
      pending = pending.slice(boundary.index + boundary[0].length);
      handleEvent(block, signal);
    }
  }
}

function showError(error, signal) {
  if (!signal?.aborted) el('error').textContent = error.message;
}

function handleEvent(block, signal) {
  if (signal.aborted) return;
  const lines = block.split(/\r?\n/);
  const type = lines.find((line) => line.startsWith('event:'))?.slice(6).trim();
  const data = lines.filter((line) => line.startsWith('data:')).map((line) => line.slice(5).trimStart()).join('\n');
  if (!data) return;
  const event = JSON.parse(data);
  if (type === 'READY') {
    connected = true;
    el('error').textContent = '';
    void Promise.all([updateRoom(signal), loadPeople(signal), loadTranscripts(signal)])
      .catch((error) => showError(error, signal));
  } else if (type === 'TRANSCRIPT_FINAL') {
    const segment = event.payload.segment;
    transcripts.set(segment.segmentId, segment);
    live.add(segment.segmentId);
    if (segment.speakerParticipantId && !people.has(segment.speakerParticipantId)) {
      void loadPeople(signal).catch((error) => showError(error, signal));
    }
  } else if (['AGENT_STATUS_CHANGED', 'COLLECTION_STATUS_CHANGED', 'MEETING_STATUS_CHANGED'].includes(type)) {
    void updateRoom(signal).catch((error) => showError(error, signal));
  }
  render();
}

async function follow(signal) {
  while (!signal.aborted) {
    try {
      await readEvents(signal);
    } catch (error) {
      showError(error, signal);
      if (/^40[134]/.test(error.message)) return;
    } finally {
      if (!signal.aborted) {
        connected = false;
        render();
      }
    }
    if (!signal.aborted) await new Promise((resolve) => setTimeout(resolve, 1500));
  }
}

function openRoom(id) {
  if (!token) throw new Error('MOA 로그인 또는 액세스 토큰을 먼저 적용해 주세요.');
  if (!/^[0-9a-f-]{36}$/i.test(id)) throw new Error('MOA 회의 UUID를 입력하세요.');
  connection?.abort();
  connection = new AbortController();
  room = id;
  detail = undefined;
  connected = false;
  people.clear();
  transcripts.clear();
  live.clear();
  el('meetingId').value = id;
  render();
  void follow(connection.signal);
}

function action(run) {
  el('error').textContent = '';
  Promise.resolve().then(run).catch(showError);
}

el('tokenForm').onsubmit = (event) => {
  event.preventDefault();
  token = el('token').value.trim();
  el('token').value = '';
  render();
};

el('meetingForm').onsubmit = (event) => {
  event.preventDefault();
  action(() => openRoom(el('meetingId').value.trim()));
};

el('urlForm').onsubmit = (event) => {
  event.preventDefault();
  action(async () => {
    if (!token) throw new Error('MOA 로그인 또는 액세스 토큰을 먼저 적용해 주세요.');
    const link = new URL(el('webexUrl').value.trim());
    if (link.protocol !== 'https:' || !(link.hostname === 'webex.com' || link.hostname.endsWith('.webex.com'))
        || link.username || link.password) {
      throw new Error('Webex HTTPS 회의 링크를 입력해 주세요.');
    }
    const button = el('createRoom');
    button.disabled = true;
    try {
      const project = await request('/api/v1/projects', {
        method: 'POST', body: { name: 'Webex 전사 테스트' },
      });
      const meeting = await request('/api/v1/projects/' + encodeURIComponent(project.projectId) + '/meetings', {
        method: 'POST',
        body: { title: 'Webex 실회의 전사 테스트', webexMeetingId: 'test-' + crypto.randomUUID(), webexJoinUrl: link.href },
      });
      openRoom(meeting.meetingId);
      await request(roomPath('/consent'), { method: 'POST', body: { decision: 'ACCEPTED' } });
      await request(roomPath('/agent/join'), { method: 'POST' });
      await updateRoom(connection.signal);
    } finally {
      button.disabled = false;
    }
  });
};

el('actions').onclick = (event) => {
  const button = event.target.closest('button');
  if (!button) return;
  action(async () => {
    if (!room) throw new Error('회의를 먼저 열어 주세요.');
    const signal = connection.signal;
    if (button.id === 'refresh') {
      await Promise.all([loadPeople(signal), loadTranscripts(signal), updateRoom(signal)]);
      return;
    }
    const name = button.dataset.action;
    const value = button.dataset.value;
    const body = name === 'consent' ? { decision: value } : name === 'collection' ? { action: value } : undefined;
    await request(roomPath('/' + name), { method: 'POST', body, signal });
    await updateRoom(signal);
    if (name === 'participants/me' && !connected && !signal.aborted) openRoom(room);
  });
};

const callback = new URLSearchParams(location.hash.slice(1));
if (callback.has('ticket')) {
  history.replaceState(null, '', location.pathname);
  action(async () => {
    if (callback.get('status') !== 'LOGIN') {
      throw new Error('MOA 가입을 먼저 완료한 Webex 계정으로 다시 로그인해 주세요.');
    }
    const result = await request('/api/v1/auth/login', { method: 'POST', body: { ticket: callback.get('ticket') } });
    token = result.accessToken;
    render();
  });
}
