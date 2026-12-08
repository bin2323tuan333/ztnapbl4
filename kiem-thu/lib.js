// Hàm dùng chung cho các script kiểm thử.
// SERVER mặc định https://localhost:443. Server dùng chứng chỉ tự ký thì chạy kèm biến môi trường
//   NODE_EXTRA_CA_CERTS=<đường dẫn tới certs/server.crt của server>
// để Node tin chứng chỉ đó (không tắt kiểm chứng chỉ).
const SERVER = (process.env.SERVER || 'https://localhost:443').replace(/\/+$/, '');
const AGENT = (process.env.AGENT || 'http://127.0.0.1:9999').replace(/\/+$/, '');
const API = SERVER + '/api/v1';

const ask = (q) => new Promise((resolve) => {
    const rl = require('readline').createInterface({ input: process.stdin, output: process.stdout });
    rl.question(q, (a) => { rl.close(); resolve(a); });
});

async function call(method, path, { token, body, cookie } = {}) {
    const headers = { 'Content-Type': 'application/json' };
    if (token) headers.Authorization = 'Bearer ' + token;
    if (cookie) headers.Cookie = cookie;
    let res;
    try {
        res = await fetch(API + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
    } catch (e) {
        const cause = e.cause ? ` (${e.cause.code || e.cause.message})` : '';
        throw new Error(`Không gọi được ${API + path}${cause}. Server chưa chạy, hoặc thiếu NODE_EXTRA_CA_CERTS khi dùng HTTPS tự ký.`);
    }
    const text = await res.text();
    let json = null;
    try { json = text ? JSON.parse(text) : null; } catch { json = { message: text }; }
    return { status: res.status, ok: res.ok, json, data: json?.data, headers: res.headers };
}

async function login(username, password) {
    const r = await call('POST', '/auth/login', { body: { username, password } });
    const cookie = (r.headers.get('set-cookie') || '').split(';')[0];
    return { ...r, token: r.data?.accessToken || null, cookie };
}

async function openViaAgent(token, appId, type = 'none') {
    let res;
    try {
        res = await fetch(`${AGENT}/open?appId=${encodeURIComponent(appId)}&type=${type}`, { headers: { Authorization: 'Bearer ' + token } });
    } catch {
        throw new Error('Không gọi được Agent ở ' + AGENT + ' (Agent chưa chạy?)');
    }
    const body = await res.json().catch(() => ({}));
    return { status: res.status, port: body.port, error: body.error };
}

module.exports = { SERVER, AGENT, API, ask, call, login, openViaAgent };
