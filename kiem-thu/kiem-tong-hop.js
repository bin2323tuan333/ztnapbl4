// Kiểm thử đầu-cuối toàn bộ luồng ZTNA trên hệ thống đang chạy (Server + Connector + Agent + một ứng dụng web nội bộ).
// Script tự tạo người dùng và rule tạm, chạy xong thì xoá, không đụng dữ liệu có sẵn.
//
// Dùng: node kiem-thu/kiem-tong-hop.js [tên ứng dụng, mặc định "Web"]
//   ADMIN_USER (mặc định admin) / ADMIN_PASS: tài khoản quản trị (không đặt thì script hỏi).
//   SERVER, AGENT, NODE_EXTRA_CA_CERTS: xem kiem-thu/lib.js.
// Yêu cầu: ứng dụng được chọn đang bật, connector của nó đang chạy và ứng dụng web nội bộ đang nghe.
const { call, login, openViaAgent, ask } = require('./lib');

const appName = process.argv[2] || 'Web';
let passed = 0, failed = 0;
const check = (ok, label, extra = '') => {
    ok ? passed++ : failed++;
    console.log(`${ok ? 'ĐẠT ' : 'LỖI '} ${label}${extra ? '  — ' + extra : ''}`);
};
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function fetchLocal(port, path) {
    try {
        const res = await fetch(`http://127.0.0.1:${port}${path}`, { signal: AbortSignal.timeout(8000) });
        return { status: res.status, text: await res.text() };
    } catch (e) {
        return { status: 0, text: String(e.cause?.code || e.message) };
    }
}

(async () => {
    const adminUser = process.env.ADMIN_USER || 'admin';
    const adminPass = process.env.ADMIN_PASS ?? await ask(`Mật khẩu ${adminUser}: `);
    const admin = await login(adminUser, adminPass);
    if (!admin.token) { console.log('Đăng nhập quản trị thất bại:', admin.json?.message); process.exit(1); }
    const A = { token: admin.token };

    const apps = (await call('GET', '/admin/resources', A)).data || [];
    const app = apps.find((r) => (r.name || '').toLowerCase().includes(appName.toLowerCase()));
    if (!app) { console.log(`Không có ứng dụng tên chứa "${appName}".`); process.exit(1); }
    console.log(`Ứng dụng thử: ${app.name} (${app.host}:${app.port})\n`);

    const suffix = Date.now().toString(36);
    const username = 'kt-' + suffix, password = 'Kt-' + suffix + '!';
    const created = await call('POST', '/admin/users', { ...A, body: { username, fullName: 'Kiểm thử ' + suffix, password, email: `${username}@kiem-thu.local`, role: 'USER' } });
    const userId = created.data?.id;
    let ruleId = null;

    try {
        check(!!userId, 'Tạo người dùng tạm', created.json?.message);

        // 1. Đăng nhập, sai mật khẩu, refresh token
        const bad = await login('khong-ton-tai-' + suffix, 'x');
        check(bad.status === 401, 'Tên đăng nhập không tồn tại → 401 (không phải 500)', 'HTTP ' + bad.status);
        const user = await login(username, password);
        check(!!user.token, 'Người dùng đăng nhập được');
        const U = { token: user.token };
        const refreshed = await call('POST', '/auth/refresh', { cookie: user.cookie });
        check(refreshed.ok && !!refreshed.data?.accessToken, 'Làm mới access token bằng cookie refresh', 'HTTP ' + refreshed.status);

        // 2. Trạng thái connector
        const connectors = (await call('GET', '/admin/connectors', A)).data || [];
        const con = connectors.find((c) => c.name === app.connectorZone) || connectors.find((c) => c.online);
        check(!!con && con.online === true, 'Connector của ứng dụng đang Online', con ? `${con.name}, IP ${con.remoteIp}` : 'không thấy connector');

        // 3. Chưa có rule → bị chặn
        const denied = await openViaAgent(user.token, app.id);
        check(denied.status === 403, 'Chưa có rule: Agent bị từ chối (403)', `HTTP ${denied.status} ${denied.error || ''}`);

        // 4. Có rule → mở được và tải được trang qua tunnel
        const rule = await call('POST', '/admin/rules', { ...A, body: { name: 'KT ' + suffix, description: 'Rule tạm của script kiểm thử', enabled: true } });
        ruleId = rule.data?.id;
        await call('PUT', `/admin/rules/${ruleId}/users`, { ...A, body: { userIds: [userId] } });
        await call('PUT', `/admin/rules/${ruleId}/resources`, { ...A, body: { resourceIds: [app.id] } });
        const opened = await openViaAgent(user.token, app.id);
        check(opened.status === 200 && opened.port > 0, 'Có rule: Agent mở cổng local', `HTTP ${opened.status} port ${opened.port}`);
        const page = opened.port ? await fetchLocal(opened.port, '/kiem-tong-hop') : { status: 0 };
        check(page.status > 0 && page.status < 500, 'Tải được trang của ứng dụng qua tunnel', `HTTP ${page.status}`);

        // 5. Phiên đang mở và ngắt phiên (giữ một kết nối mở để có phiên)
        let sessionCut = false;
        if (opened.port) {
            const net = require('net');
            const sock = net.connect(opened.port, '127.0.0.1');
            sock.on('error', () => {});
            sock.on('close', () => { sessionCut = true; });
            await sleep(1500);
            const sessions = (await call('GET', '/admin/sessions', A)).data || [];
            const mine = sessions.find((s) => s.username === username);
            check(!!mine, 'Phiên hiện ở trang "Phiên đang hoạt động"', mine ? `IP ${mine.clientIp}` : `có ${sessions.length} phiên`);
            if (mine) {
                const del = await call('DELETE', `/admin/sessions/${mine.streamId}`, A);
                await sleep(1500);
                check(del.ok && sessionCut, 'Quản trị viên ngắt phiên → kết nối của người dùng bị đóng', `HTTP ${del.status}`);
            }
            sock.destroy();
        }

        // 6. Điều kiện ngữ cảnh: dải IP và khung giờ
        const detail = (await call('GET', `/admin/rules/${ruleId}`, A)).data;
        const base = { name: detail.name, description: detail.description, expiresAt: detail.expiresAt };
        await call('PUT', `/admin/rules/${ruleId}`, { ...A, body: { ...base, allowedCidrs: '203.0.113.0/24' } });
        const ipDenied = await openViaAgent(user.token, app.id);
        check(ipDenied.status === 403, 'Rule chỉ cho dải IP khác: bị từ chối', `HTTP ${ipDenied.status} ${ipDenied.error || ''}`);

        const now = new Date();
        const hhmm = (d) => d.toTimeString().slice(0, 5);
        const later = new Date(now.getTime() + 2 * 3600e3), later2 = new Date(now.getTime() + 3 * 3600e3);
        await call('PUT', `/admin/rules/${ruleId}`, { ...A, body: { ...base, allowedFrom: hhmm(later), allowedTo: hhmm(later2) } });
        const timeDenied = await openViaAgent(user.token, app.id);
        check(timeDenied.status === 403, 'Rule ngoài khung giờ: bị từ chối', `HTTP ${timeDenied.status} ${timeDenied.error || ''}`);

        const badCidr = await call('PUT', `/admin/rules/${ruleId}`, { ...A, body: { ...base, allowedCidrs: 'khong-phai-ip' } });
        check(badCidr.status === 400, 'Dải IP sai định dạng bị server từ chối (400)', badCidr.json?.code);

        await call('PUT', `/admin/rules/${ruleId}`, { ...A, body: base });
        const again = await openViaAgent(user.token, app.id);
        check(again.status === 200, 'Bỏ điều kiện: mở lại được', `HTTP ${again.status}`);

        // 7. Thu hồi quyền khi đang dùng: tắt rule → phiên đang mở bị cắt
        if (again.port) {
            const net = require('net');
            let cut = false;
            const sock = net.connect(again.port, '127.0.0.1');
            sock.on('error', () => {});
            sock.on('close', () => { cut = true; });
            await sleep(1500);
            await call('PATCH', `/admin/rules/${ruleId}/toggle`, A);
            await sleep(2000);
            check(cut, 'Tắt rule khi đang kết nối → phiên bị cắt ngay');
            sock.destroy();
        }

        // 8. Đổi mật khẩu
        const wrong = await call('PATCH', '/users/me/password', { ...U, body: { currentPassword: 'sai', newPassword: 'MatKhauMoi1' } });
        check(wrong.status === 400, 'Đổi mật khẩu với mật khẩu cũ sai → 400', wrong.json?.code);
        const changed = await call('PATCH', '/users/me/password', { ...U, body: { currentPassword: password, newPassword: 'MatKhauMoi1' } });
        check(changed.ok, 'Đổi mật khẩu thành công', 'HTTP ' + changed.status);
        check((await login(username, 'MatKhauMoi1')).token != null, 'Đăng nhập bằng mật khẩu mới');
    } catch (e) {
        failed++;
        console.log('LỖI  ' + e.message);
    } finally {
        if (ruleId) await call('DELETE', `/admin/rules/${ruleId}`, A);
        if (userId) {
            const del = await call('DELETE', `/admin/users/${userId}`, A);
            if (!del.ok) await call('PATCH', `/admin/users/${userId}/block`, A);
        }
    }
    console.log(`\nKết quả: ${passed} đạt, ${failed} lỗi`);
    process.exit(failed ? 1 : 0);
})();
