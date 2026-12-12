// Load test for AgileFlow, written for k6 (https://k6.io).
//
//   k6 run -e BASE_URL=http://localhost:8080 scripts/load-test.js
//
// Optional: -e VUS=20 -e DURATION=60s
// It registers ONE account (sign-up is rate limited to 20 a minute per address), builds a
// few boards, then has simulated users read and edit them. Needs a database you can fill
// with throwaway data, so point it at a local container, not at real users' data.
import http from 'k6/http';
import { check } from 'k6';
import { Rate } from 'k6/metrics';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const BOARDS = 10;
const JSON_HEADERS = { 'Content-Type': 'application/json' };

const writeFailures = new Rate('write_failures');

export const options = {
  vus: Number(__ENV.VUS || 20),
  duration: __ENV.DURATION || '60s',
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<500'],
    write_failures: ['rate<0.01'],
  },
};

function post(path, body, token) {
  return http.post(`${BASE}${path}`, JSON.stringify(body), {
    headers: { ...JSON_HEADERS, Authorization: `Bearer ${token}` },
  });
}

export function setup() {
  const email = `load-${Date.now()}@example.com`;
  const registered = http.post(
    `${BASE}/api/auth/register`,
    JSON.stringify({ email, name: 'Load Test', password: 'load-test-password-1' }),
    { headers: JSON_HEADERS },
  );
  if (registered.status !== 201 && registered.status !== 200) {
    throw new Error(`registration answered ${registered.status}: ${registered.body}`);
  }
  const token = registered.json('token');

  const boards = [];
  for (let i = 0; i < BOARDS; i++) {
    const board = post('/api/boards', { name: `Load board ${i}` }, token).json();
    const detail = http
      .get(`${BASE}/api/boards/${board.id}`, { headers: { Authorization: `Bearer ${token}` } })
      .json();
    const [todo, doing] = detail.columns;
    for (let t = 0; t < 5; t++) {
      post(`/api/columns/${todo.id}/tasks`, { title: `Seed task ${t}` }, token);
    }
    boards.push({ id: board.id, todo: todo.id, doing: doing.id });
  }
  return { token, boards };
}

export default function (data) {
  const auth = { headers: { Authorization: `Bearer ${data.token}` } };
  const board = data.boards[(__VU - 1) % data.boards.length];
  const roll = Math.random();

  if (roll < 0.6) {
    // Opening a board: the most common thing a user does.
    const res = http.get(`${BASE}/api/boards/${board.id}`, auth);
    check(res, { 'board loaded': (r) => r.status === 200 });
  } else if (roll < 0.75) {
    const res = http.get(`${BASE}/api/boards`, auth);
    check(res, { 'board list loaded': (r) => r.status === 200 });
  } else if (roll < 0.9) {
    const res = post(`/api/columns/${board.todo}/tasks`, { title: `Task ${__ITER}`, priority: 'HIGH' }, data.token);
    writeFailures.add(res.status !== 201);
  } else {
    // Move the first task of the column to the top of the other column and back.
    const detail = http.get(`${BASE}/api/boards/${board.id}`, auth).json();
    const first = detail.columns[0].tasks[0];
    if (first) {
      const res = http.put(
        `${BASE}/api/tasks/${first.id}/position`,
        JSON.stringify({ columnId: board.doing, position: 0 }),
        { headers: { ...JSON_HEADERS, Authorization: `Bearer ${data.token}` } },
      );
      writeFailures.add(res.status !== 200);
    }
  }
}
