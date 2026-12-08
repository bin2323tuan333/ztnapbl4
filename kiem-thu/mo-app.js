// Mở một ứng dụng qua Agent thay cho người dùng (giống bấm "Mở" trên Portal nhưng không bật Chrome),
// rồi gửi thử 1 request qua tunnel. Dùng để kiểm T4 (không có rule thì bị từ chối) và N1 (nhiều người chung 1 Agent).
// Dùng: node kiem-thu/mo-app.js <tài khoản> [chuỗi trong tên ứng dụng, mặc định "Web"]
//   Hỏi mật khẩu của tài khoản đó và của admin (để tra id ứng dụng). Có thể đặt sẵn PASS và ADMIN_PASS.
//   SERVER, AGENT, NODE_EXTRA_CA_CERTS: xem kiem-thu/lib.js.
const { call, login, openViaAgent, ask, AGENT } = require('./lib');
const [, , username, appName = 'Web'] = process.argv;
if (!username) { console.log('Dùng: node kiem-thu/mo-app.js <tài khoản> [tên ứng dụng]'); process.exit(1); }

(async () => {
    const pass = process.env.PASS ?? await ask(`Mật khẩu ${username}: `);
    const adminPass = process.env.ADMIN_PASS ?? await ask('Mật khẩu admin (để tra id ứng dụng): ');
    const user = await login(username, pass), admin = await login('admin', adminPass);
    if (!user.token || !admin.token) { console.log('Đăng nhập thất bại (sai mật khẩu, tài khoản bị khoá, hoặc Server chưa chạy).'); process.exit(1); }
    const res = await call('GET', '/admin/resources', { token: admin.token });
    const list = Array.isArray(res.data) ? res.data : (res.data?.content || []);
    const app = list.find(r => (r.name || '').toLowerCase().includes(appName.toLowerCase()));
    if (!app) { console.log(`Không có ứng dụng nào tên chứa "${appName}". Có: ${list.map(r => r.name).join(', ')}`); process.exit(1); }
    console.log(`Người dùng: ${username}   Ứng dụng: ${app.name} (${app.host}:${app.port})`);

    const r = await openViaAgent(user.token, app.id).catch(e => { console.log(e.message); process.exit(1); });
    console.log(`Agent ${AGENT} trả về: HTTP ${r.status}  ${r.port ? 'port ' + r.port : r.error || ''}`);
    if (!r.port) { console.log('=> KHÔNG được mở ứng dụng.'); return; }
    try {
        const page = await (await fetch(`http://127.0.0.1:${r.port}/thu-tu-${username}`, { signal: AbortSignal.timeout(8000) })).text();
        console.log(`=> ĐÃ MỞ qua cổng local ${r.port}. Nội dung nhận được: ${page.replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim().slice(0, 120)}`);
    } catch (e) { console.log(`=> Agent mở cổng ${r.port} nhưng request qua tunnel lỗi: ${e.message}`); }
})();
