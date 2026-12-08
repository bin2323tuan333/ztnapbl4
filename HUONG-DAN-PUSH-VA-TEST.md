# Hướng dẫn: push lên GitHub và kiểm thử

Tài liệu gồm 2 phần:
- **Phần A**: push nhánh `hoan-thien` (các commit hoàn thiện) lên GitHub, mở Pull Request vào `main`.
- **Phần B**: chạy toàn bộ hệ thống trên 1 máy (XAMPP + Eclipse/terminal + VS Code), kiểm lần lượt từng chức năng, rồi thử trên 2 máy LAN.

Mọi lệnh dưới đây gõ trong **PowerShell** (Windows Terminal hoặc terminal của VS Code), ở thư mục gốc repo, trừ khi ghi khác.
Mật khẩu tài khoản mẫu và token connector **không** chép vào tài liệu này. Xem ở:
- Tài khoản mẫu (admin, user, alice, bob, locked): `ztna-server/src/main/java/com/example/ztna_server/config/DataInit.java`, dòng 82–98.
- Token của connector mẫu: cùng file, dòng 38.

---

## Phần A – Push lên GitHub

### A1. Kiểm tra công cụ (chỉ làm lần đầu)

```powershell
git --version
```
Nếu báo không tìm thấy lệnh: cài Git for Windows rồi mở lại terminal. Khai báo tác giả commit (mỗi máy một lần):
```powershell
git config --global user.name "Ten Cua Ban"
```
```powershell
git config --global user.email "email-dang-ky-github@example.com"
```

### A2. Kiểm tra repo trước khi push

```powershell
cd $HOME\Documents\ztnapbl4-real
```
```powershell
git status
```
Mong đợi: `On branch hoan-thien` và `nothing to commit, working tree clean`.
File `connector/dependency-reduced-pom.xml` hiện `modified` sau khi build là file Maven tự sinh: trả lại bằng `git restore connector/dependency-reduced-pom.xml`, không commit.
Thư mục `certs/` (chứng chỉ server tự tạo) đã nằm trong `.gitignore`, không bao giờ commit.

Xem các commit sẽ được push:
```powershell
git log --oneline origin/main..hoan-thien
```

### A3. Build và chạy test lần cuối

```powershell
.\ztna-server\mvnw.cmd -f pom.xml package
```
Mong đợi: `BUILD SUCCESS`, phần test của ztna-server báo `Tests run: 21, Failures: 0, Errors: 0`.
```powershell
cd ztna-portal-ui; npm run build; cd ..
```
Mong đợi: kết thúc bằng `built in ...`, không có `error TS`.

### A4. Push nhánh

```powershell
git push -u origin hoan-thien
```
Lần đầu Windows có thể mở cửa sổ đăng nhập GitHub: đăng nhập bằng tài khoản có quyền vào repo.
Mong đợi cuối cùng: `branch 'hoan-thien' set up to track 'origin/hoan-thien'`.
Lần push sau chỉ cần `git push`. Lệnh này chỉ tạo/cập nhật nhánh `hoan-thien` trên GitHub, nhánh `main` chỉ đổi khi bấm **Merge** ở Pull Request.

### A5. Mở Pull Request

1. Vào trang repo trên GitHub. Bấm thanh vàng **Compare & pull request** của nhánh `hoan-thien`.
   (Không thấy thì vào tab **Pull requests** → **New pull request**, chọn `base: main` ← `compare: hoan-thien`.)
2. Tiêu đề ví dụ: `Hoàn thiện: TLS, chính sách theo giờ/IP, quản lý phiên, đổi mật khẩu, test`. Mô tả: dán mục "Đã sửa" mới nhất trong `REVIEW.md` (nếu có) hoặc danh sách commit.
3. Bấm **Create pull request**. Nhờ một thành viên khác kéo nhánh về chạy Phần B rồi mới **Merge**.

### A6. Thành viên khác lấy nhánh về để thử

```powershell
git fetch origin
```
```powershell
git checkout hoan-thien
```
Sau đó build như A3 và chạy Phần B.

---

## Phần B – Kiểm thử trên máy local

### B0. Chuẩn bị

| Cần có | Kiểm bằng |
|---|---|
| JDK 21 | `java -version` in ra `21` |
| Node 20 trở lên | `node -v` |
| XAMPP (MySQL) | XAMPP Control Panel |
| Trình duyệt | Agent mở ứng dụng web bằng trình duyệt mặc định |

**Quan trọng về cổng:**
- Trong XAMPP chỉ **Start MySQL**, **không** Start Apache (Apache dùng cổng 443, trùng cổng REST của ZTNA Server).
- Các cổng phải trống: 443, 8443, 9443 (Server), 9999 (Agent), 3000 (giao diện), 8081–8083 (ứng dụng nội bộ giả). Kiểm (không in gì là trống):
  ```powershell
  netstat -ano | findstr ":443 "
  ```

**Console tiếng Việt:** chạy `chcp 65001` trong mỗi cửa sổ PowerShell trước khi chạy `java`, nếu không log tiếng Việt hiện thành dấu `?`.

**Build một lần:**
```powershell
.\ztna-server\mvnw.cmd -f pom.xml -DskipTests package
```

**Dữ liệu cũ:** bản này thêm 3 cột vào bảng `rules` (`allowed_from`, `allowed_to`, `allowed_cidrs`). Server tự thêm cột khi khởi động (`ddl-auto: update`), dữ liệu cũ giữ nguyên, không cần xoá database.

### B1. Khởi động hệ thống (5 cửa sổ terminal)

**Cửa sổ 1 – ZTNA Server**
```powershell
java -jar ztna-server\target\ztna-server-0.0.1-SNAPSHOT.jar --spring.datasource.password=
```
(MySQL có mật khẩu thì thay bằng `--spring.datasource.password=<mật-khẩu>`. Eclipse: Run Configurations → Arguments → Program arguments.)

Mong đợi trong log:
- Lần đầu: `[TLS] Đã tạo chứng chỉ tự ký` (file `certs\server.crt`, `certs\server.key` trong thư mục đang chạy). Các lần sau: `[TLS] Dùng chứng chỉ có sẵn`.
- `Started ZtnaServerApplication`.
- DB trống: `[DataInit] Đã thêm connector demo`, `[DataInit] Đã thêm 3 ứng dụng demo`.
- Cảnh báo `JWT_SECRET chưa đặt ... dùng secret ngẫu nhiên` là đúng thiết kế (xem mục 14).

Chạy bằng Eclipse thì thư mục chạy là `ztna-server\`, chứng chỉ nằm ở `ztna-server\certs\`. Các lệnh dưới giả sử chạy jar ở thư mục gốc (chứng chỉ ở `certs\`); chạy Eclipse thì đổi đường dẫn tương ứng.

**Cửa sổ 2 – Ứng dụng nội bộ giả**
```powershell
node kiem-thu\web-gia.js
```
Mong đợi: `web-gia đang chạy ở cổng 8081`, `8082`, `8083`. Mỗi request đi qua tunnel được in ra ở đây.

**Cửa sổ 3 – Connector**
```powershell
$env:SERVER_URL = "wss://localhost:8443/connector"
```
```powershell
$env:CONNECTOR_TOKEN = "TOKEN_THAT"
```
Thay `TOKEN_THAT` bằng token thật: mở `DataInit.java` dòng 38, chép phần chữ nằm giữa hai dấu ngoặc kép trong `connectionString("...")` (hoặc đăng nhập admin → Connectors → bấm xem `Local Agent Demo` → Connection String). Dán nguyên dòng mẫu có dấu `< >` thì connector báo lỗi và dừng.
```powershell
java -jar connector\target\connector-1.0-SNAPSHOT.jar
```
Connector tự dùng `certs\server.crt` nếu có trong thư mục đang chạy (hoặc đặt `$env:SERVER_CERT`).
Mong đợi: `Ghim chứng chỉ server: ...`, `Đã kết nối tới wss://localhost:8443/connector`, `Bắt tay WebSocket xong`. Log Server: `[Connector] Online: Local Agent Demo` và `Đã gửi bảng định tuyến ... 3 ứng dụng`.

**Cửa sổ 4 – Agent**
```powershell
java -jar agent\target\agent-1.0-SNAPSHOT.jar
```
Mong đợi: `ZTNA Server: wss://localhost:9443/app`, `Agent đang nghe tại http://127.0.0.1:9999`. Agent chỉ kết nối tới Server khi có yêu cầu mở ứng dụng đầu tiên.

**Cửa sổ 5 – Giao diện**
```powershell
cd ztna-portal-ui; npm run dev
```
1. Mở https://localhost:443 trong trình duyệt → cảnh báo chứng chỉ → **Nâng cao → Tiếp tục tới localhost**. (Chỉ làm một lần cho mỗi trình duyệt; bỏ qua bước này thì trang đăng nhập báo không kết nối được server.)
2. Mở http://localhost:3000. Đăng nhập admin → trang quản trị. Đăng nhập user → `/portal`.

Mẹo: thao tác admin và user cùng lúc thì mở user trong cửa sổ **ẩn danh** (Ctrl+Shift+N); cửa sổ ẩn danh cũng phải làm lại bước 1.

**Biến cho các script Node** (đặt trong mỗi cửa sổ chạy `node kiem-thu\...`, trừ web-gia):
```powershell
$env:NODE_EXTRA_CA_CERTS = "$PWD\certs\server.crt"
```
Script mặc định gọi `https://localhost:443`; máy khác thì đặt `$env:SERVER = "https://<IP-Server>:443"`.

### B2. Kiểm tổng hợp bằng một script (nên chạy đầu tiên)

```powershell
node kiem-thu\kiem-tong-hop.js
```
Script hỏi mật khẩu admin (hoặc đặt sẵn `$env:ADMIN_PASS`), tự tạo một người dùng và rule tạm, chạy xong thì xoá.
Mong đợi dòng cuối: `Kết quả: 18 đạt, 0 lỗi`. Script kiểm: đăng nhập sai bị chặn sau 5 lần (429), chưa có rule thì bị từ chối, có rule thì mở được và dữ liệu đi qua tunnel, trang Phiên thấy phiên và ngắt được, rule giới hạn dải IP / khung giờ thì bị từ chối, CIDR sai bị báo lỗi, tắt rule thì phiên bị cắt, đổi mật khẩu.

### B3. Kiểm từng chức năng

Cột "Mong đợi" là kết quả đúng. Thấy khác thì ghi lại log Server (cửa sổ 1) và Agent (cửa sổ 4).

#### 1. TLS và ghim chứng chỉ
- Log Agent/Connector có `Ghim chứng chỉ server`. Trang admin → Connectors: cột **Kết nối** hiện **Online**, kèm thời điểm và IP.
- Chép một file `.crt` khác (hoặc tạo chứng chỉ mới bằng cách đổi tên thư mục `certs` rồi chạy lại Server) và trỏ `SERVER_CERT` của Connector cũ vào chứng chỉ cũ → Connector **không** kết nối được (lỗi bắt tay TLS), cứ vài giây thử lại.
- Agent nhận sai địa chỉ: `java -jar agent\target\agent-1.0-SNAPSHOT.jar http://abc` → báo `Địa chỉ Server phải có dạng wss://<host>:<port>/app ...` rồi dừng.

#### 2. Không có rule thì không mở được ứng dụng
```powershell
node kiem-thu\mo-app.js user
```
Script hỏi mật khẩu user và admin (hoặc `$env:PASS`, `$env:ADMIN_PASS`). Mong đợi khi user chưa có rule:
- `Agent ... trả về: HTTP 403  Không có rule cho phép truy cập ứng dụng này` và `=> KHÔNG được mở ứng dụng.`
- web-gia không in gì. Trang **Nhật ký & Kiểm toán → Log truy cập** có dòng **DENY**.

#### 3. Cấp quyền rồi mở ứng dụng từ Portal
1. Admin: **Phân quyền → Quản lý quyền** → **Thêm Rule** tên `R-test` → mở rule, gán người dùng `user` và ứng dụng `Demo Web Nginx`.
2. Cửa sổ ẩn danh: đăng nhập `user` → Portal hiện `Demo Web Nginx` → bấm mở → trình duyệt mở tab `http://127.0.0.1:<cổng>` hiện "Ứng dụng nội bộ (cổng 8082)".
3. web-gia in `[web-gia:8082] ... GET /`. Log truy cập có **ALLOW**.
4. Bằng script: `node kiem-thu\mo-app.js user` → `HTTP 200  port ...` và `=> ĐÃ MỞ qua cổng local ...`.

#### 4. Nhiều người dùng chung một Agent không hưởng quyền của nhau
`alice` không có rule. Chạy `mo-app.js user`, `mo-app.js alice`, `mo-app.js user` liên tiếp: `user` luôn **ĐÃ MỞ**, `alice` luôn **403**.

#### 5. Trang "Phiên đang hoạt động" và thu hồi phiên tức thì
1. `node kiem-thu\mo-app.js user` → ghi lại số cổng ở dòng `ĐÃ MỞ qua cổng local <cổng>`.
2. Terminal khác: `node kiem-thu\giu-phien.js <cổng> 120` → in `nhận phản hồi /lan-1`, `/lan-2`... mỗi giây.
3. Admin mở **Nhật ký & Kiểm toán → Phiên đang hoạt động**: thấy phiên của `user` (tự làm mới 5 giây).
   Mỗi dòng là một kết nối TCP. Mở ứng dụng web bằng trình duyệt thì phiên còn tới khi trình duyệt hoặc web nội bộ đóng kết nối rảnh (web-gia giữ 10 phút, trình duyệt Chrome/Edge thường giữ khoảng 5 phút); SSH/MySQL thì phiên còn suốt lúc đang dùng.
4. Bấm **Ngắt** → trong khoảng 1 giây giu-phien in `>>> KẾT NỐI ĐÃ BỊ ĐÓNG <<<`.

Lặp lại bước 1–2, mỗi lần thay bước 4 bằng **một** thao tác sau, lần nào cũng phải thấy kết nối bị đóng:
- Tắt rule `R-test` (công tắc ở trang Quản lý quyền). Xong thì bật lại.
- Khoá tài khoản `user`. Xong thì mở khoá.
- Bỏ `user` khỏi rule. Xong thì thêm lại.
- Tắt ứng dụng `Demo Web Nginx`. Xong thì bật lại.
- Sửa rule đặt **hạn** sau 1–2 phút: phiên bị cắt muộn nhất khoảng 15 giây sau giờ hạn. Xong thì bỏ hạn.

Thay đổi không liên quan (sửa mô tả ứng dụng khác) **không** cắt phiên.

#### 6. Chính sách theo khung giờ và dải IP
1. Mở rule `R-test` → nút bút chì (**Sửa Rule**).
2. **Khung giờ được truy cập**: đặt một khoảng không chứa giờ hiện tại (ví dụ bây giờ 15:00 thì đặt 08:00–09:00) → Lưu. Danh sách rule hiện nhãn khung giờ. `mo-app.js user` → **403** "ngoài khung giờ". Khung giờ qua đêm (22:00–06:00) được hỗ trợ.
3. Bấm **Bỏ** khung giờ. **Dải IP được truy cập**: `203.0.113.0/24` → Lưu → `mo-app.js user` → **403** (IP 127.0.0.1 không thuộc dải). Đổi thành `127.0.0.1/32` (hoặc dải LAN của máy) → mở được.
4. Nhập dải IP sai (`abc`) → báo lỗi, không lưu.
5. Xoá dải IP → Lưu.

#### 7. Đổi mật khẩu và chặn đăng nhập sai
- Bấm tên ở góc phải → **Đổi mật khẩu**: mật khẩu hiện tại sai → báo lỗi; đúng → đổi được, đăng nhập lại bằng mật khẩu mới. (Đổi lại mật khẩu cũ sau khi thử nếu cần.)
- Đăng nhập sai mật khẩu `bob` 5 lần → lần thứ 6 báo bị tạm chặn (429), kể cả khi nhập đúng. Chờ vài phút hoặc khởi động lại Server để mở.
- Đăng nhập bằng tên không tồn tại → báo sai tài khoản hoặc mật khẩu (401), không phải lỗi 500.

#### 8. Ứng dụng nội bộ không chạy thì báo lỗi, không treo
1. Sửa ứng dụng `Demo Web Nginx`, đổi cổng **8082 → 8099** → Lưu.
2. User mở ứng dụng → tab trình duyệt hiện ngay trang **"Không truy cập được ứng dụng"** (HTTP 502), không quay vòng mãi.
3. Đổi cổng lại **8082**.

#### 9. Lỗi nghiệp vụ hiện thông báo rõ ràng
- Tạo rule trùng tên `R-test` → báo **"Tên Rule đã tồn tại"**.
- Xoá connector `Local Agent Demo` khi còn ứng dụng → báo connector đang có ứng dụng, connector vẫn còn.

#### 10. Tắt connector thì ngắt kết nối của nó
1. Mở một phiên `giu-phien.js` như mục 5.
2. Admin **tắt** connector `Local Agent Demo`.
3. Mong đợi:
   - giu-phien in `KẾT NỐI ĐÃ BỊ ĐÓNG`. Cột Kết nối chuyển **Offline** (tự làm mới 10 giây).
   - Cửa sổ connector in `Mất kết nối tới ...`, rồi thử lại sau 1, 2, 4… tối đa 10 giây và bị từ chối tiếp.
   - Log Server: `Token sai hoặc connector đang tắt, từ chối kết nối`.
   - User bấm F5: Portal không còn ứng dụng của connector này.
4. **Bật** lại connector → trong vòng 10 giây connector nối lại (`[Connector] Online`), mở ứng dụng lại được.

#### 11. Server khởi động lại
1. Đang có phiên mở, dừng Server (Ctrl+C cửa sổ 1).
2. Mong đợi: Agent đóng các cổng local đang mở, Connector in `Mất kết nối` và thử lại liên tục.
3. Chạy lại Server → Connector tự nối lại (cùng chứng chỉ trong `certs\`). Người dùng mở ứng dụng lại được (nếu không đặt `JWT_SECRET` thì phải đăng nhập lại).

#### 12. Token, đăng xuất, khoá tài khoản (script tự động)
Script sẽ **khoá rồi mở khoá lại** tài khoản `user`.
```powershell
node kiem-thu\kiem-token.js
```
Mong đợi dòng cuối: `Kết quả: 14 đạt, 0 không đạt`. Kiểm: refresh token không dùng thay access token được; đăng xuất thì refresh cũ bị từ chối; khoá user thì token cũ mất tác dụng ngay, mở khoá thì dùng lại được.

Trên giao diện: **Đăng xuất** rồi bấm Back hoặc vào thẳng http://localhost:3000/dashboard → bị đưa về trang đăng nhập.

#### 13. Kênh lạ không chèn được dữ liệu vào phiên của người khác
1. Mở một phiên `giu-phien.js <cổng> 120` như mục 5.
2. Lấy streamId: trang **Phiên đang hoạt động** hoặc log Server dòng `[Lifecycle] Mở phiên stream=...`.
3. Terminal khác (đã đặt `NODE_EXTRA_CA_CERTS`):
   ```powershell
   node kiem-thu\chen-stream.js <streamId>
   ```
4. Mong đợi: web-gia **không** in `/CHEN-TRAI-PHEP`; giu-phien vẫn nhận phản hồi đều; log Server có `Từ chối frame: stream=... không thuộc kênh gửi` và `Bỏ qua CLOSE: stream=... không thuộc kênh gửi`.

#### 14. Secret và mật khẩu đọc từ biến môi trường
- Không đặt `JWT_SECRET` → cảnh báo `JWT_SECRET chưa đặt ...`; khởi động lại Server thì người dùng phải đăng nhập lại.
- Đặt secret ≥ 32 ký tự trước khi chạy Server → không còn cảnh báo, token còn hiệu lực sau khi khởi động lại:
  ```powershell
  $env:JWT_SECRET = "mot-chuoi-bi-mat-dai-it-nhat-32-ky-tu-123"
  ```
- Danh sách biến đầy đủ: `.env.example`. Lưu ý PowerShell: `$env:DB_PASSWORD = ""` **xoá** biến chứ không đặt rỗng; muốn mật khẩu rỗng thì dùng tham số `--spring.datasource.password=`.

#### 15. Docker cho máy Server (chỉ khi máy có Docker Desktop)
**Chưa được kiểm** (máy sửa lỗi không có Docker).
1. Tắt Server và MySQL XAMPP đang chạy (trùng cổng).
2. `Copy-Item .env.example .env`, mở `.env`, đặt `DB_PASSWORD`, `JWT_SECRET` (≥ 32 ký tự), `TLS_HOSTNAMES=<IP LAN máy này>`.
3. `docker compose up -d --build`
4. Mong đợi: `docker compose ps` có `mysql`, `server`, `web` đang chạy; thư mục `certs\` xuất hiện ở thư mục gốc. Mở https://localhost:443 chấp nhận chứng chỉ, rồi http://localhost:3000 đăng nhập được. Connector và Agent chạy như B1 với `SERVER_CERT` trỏ tới `certs\server.crt`.
5. Tắt: `docker compose down` (dữ liệu giữ trong volume `ztna_mysql`).

### B4. Thử trên 2 máy trong LAN (nên làm trước buổi demo)

- **Máy Server:** chạy cửa sổ 1 và 5 (hoặc Docker). Mở firewall cho cổng 443, 8443, 9443, 3000. Lấy IP bằng `ipconfig`. Chép `certs\server.crt` sang USB hoặc thư mục chia sẻ.
- **Máy Connector:** chép `server.crt` vào thư mục chạy, chạy `web-gia.js`, rồi chạy connector với `SERVER_URL=wss://<IP-Server>:8443/connector` và `SERVER_CERT=server.crt`. Ứng dụng `localhost:8082` lúc này là localhost **của máy connector**.
- **Máy người dùng:** `java -jar agent-1.0-SNAPSHOT.jar wss://<IP-Server>:9443/app server.crt`. Mở https://<IP-Server>:443 chấp nhận chứng chỉ, rồi mở http://<IP-Server>:3000, đăng nhập user, mở ứng dụng.
- Rule giới hạn dải IP: IP mà Server thấy là IP LAN của **máy người dùng** (xem cột IP ở trang Phiên).
- Script chạy từ máy khác: `$env:SERVER = "https://<IP-Server>:443"` và `NODE_EXTRA_CA_CERTS` trỏ tới `server.crt`.

### B5. Dọn dẹp

- Ctrl+C ở từng cửa sổ để dừng Server, Connector, Agent, web-gia, giao diện.
- Xoá rule `R-test` nếu không cần. Đổi lại cổng ứng dụng thành 8082 nếu đã đổi ở mục 8.
