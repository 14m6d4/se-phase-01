# Kết quả kiểm thử hiệu năng Phase 2 trên Kaggle

Notebook Kaggle CPU [duongtung1812/kiem-thu-performance-ktpm](https://www.kaggle.com/code/duongtung1812/kiem-thu-performance-ktpm) đã chạy độc lập hai phiên tại commit `6028d40` trên nhánh `main` của kho `Duonglt1812/se-phase-02-test` vào ngày 2026-12-07 và hoàn thành đủ năm scenario (`n = 2` lần chạy, Run 1 và Run 2). Output thô nằm ngoài Git; chỉ báo cáo này và sáu biểu đồ PNG vẽ chồng hai lần chạy trong `docs/loadtest-phase2/` được lưu trong kho mã nguồn. Báo cáo đối chiếu trực tiếp bộ kết quả Phase 2 (`n = 2`) với Phase 1 baseline tại commit `4d40ac3` (`n = 2`, Run 1 và Run 2) trong [loadtest-baseline.vi.md](loadtest-baseline.vi.md).

## Tóm tắt

![Tóm tắt kết quả kiểm thử Phase 2: step cao nhất còn giữ được của hai lần chạy và năm scenario](loadtest-phase2/summary.png)

| Scenario | Phase 1 giữ được, it/s (R1 / R2) | Phase 2 giữ được, it/s (R1 / R2) | Tăng tuyệt đối (it/s và RPS) | Tăng % và hệ số gấp | Hỏng đầu tiên (P1 lên P2, it/s) | Tầng quá tải đầu tiên ở Phase 2 |
|---|---:|---:|---:|---:|---:|---|
| account | 1,200 / 1,200 | 1,200 / 1,200 | 0 it/s (0 RPS); giảm p95 tại 1,200 xuống 11.00 / 8.68 ms | 0.00% (1.00x); giảm p95 tại 1,200 đạt -88.61% đến -95.11% | 1,600 / 1,600 lên 1,600 / 1,600 (0.00%) | Rơi 207 / 596 iteration và p95 368.25 / 516.35 ms từ nghẽn mở kết nối TCP (`http_req_connecting` đỉnh 1,079.02 / 1,083.04 ms với 1,607 / 1,618 VU) khi Java CPU dùng 71.23% / 76.79%, Tomcat đỉnh 7 / 4 trên 40, PostgreSQL CPU 1.03% / 1.42% |
| browse | 400 / 400 | 800 / 800 | +400 it/s (+800 RPS) | +100.00% (2.00x) | 600 / 600 lên 1,200 / 1,200 (+600 it/s, +100.00%) | Vượt p95 ở 1,200 it/s (`327.62 / 313.85 ms`, 0 / 58 dropped, k6 CPU 78.57% / 75.52%, `connecting` đỉnh 393.02 / 669.41 ms), Java CPU 124.20% / 117.78%, Tomcat đỉnh 3 / 3 trên 40 |
| book | 50 / none | 75 / 75 | +25 it/s (+50 RPS) so với R1; từ none lên 75 it/s so với R2 | +50.00% (1.50x) so với R1 | 75 / 50 lên 100 / 100 (+25 / +50 it/s, +33.33% / +100.00%) | Rơi 56 / 36 iteration do đồng bộ đĩa ghi WAL trên đĩa ảo Kaggle (`iowait` 17.85% / 17.24%, commit trung bình 3.018 / 2.856 ms); p95 chỉ 7.34 / 6.40 ms và 100.00% check đạt |
| contention | 200 / 400 | 800 / 600 | +600 / +400 it/s so với R1; +400 / +200 it/s so với R2 | 4.00x / 3.00x so với R1; 2.00x / 1.50x so với R2 | 300 / 600 lên 1,200 / 800 | Run 1 bão hòa 3 core CPU (261.15% Java và PostgreSQL), Tomcat 40/40 và 70,006 rollback ở 1,200 it/s; Run 2 vượt p95 ở 800 it/s (`392.26 ms`, 0 dropped) khi Tomcat đạt đỉnh 30/40 |
| race | 200 / 300 | 600 / 600 | +400 it/s so với R1; +300 it/s so với R2 | +200.00% (3.00x) so với R1; +100.00% (2.00x) so với R2 | 300 / 400 lên 800 / 800 (+500 / +400 it/s, +166.67% / +100.00%) | Vượt p95 ở 800 it/s (`220.94 / 204.19 ms`, 0 / 0 dropped, 188 / 111 `busy 409`), trung bình 4.71 / 4.94 backend PostgreSQL chờ Lock, Tomcat 40/40 và 45,670 / 44,317 rollback |

Bốn trên năm scenario của Phase 2 (`account`, `browse`, `book`, `race`) giữ cùng một ngưỡng thông lượng bền vững ở cả hai lần chạy, riêng `contention` đạt 800 it/s ở Run 1 và 600 it/s ở Run 2. So với Phase 1, Phase 2 tăng gấp đôi `browse` (400 lên 800 it/s, 1,600.0 RPS), tăng `book` từ 50 / none lên 75 / 75 it/s với 100.00% check đạt ở cả 6 step, tăng `contention` lên 800 / 600 it/s (2.00x đến 4.00x) và `race` lên 600 / 600 it/s (2.00x đến 3.00x). Toàn bộ 25 step `contention` (13 step) và `race` (12 step) ở cả hai phiên đều đạt kiểm tra SQL với 0 ghế trùng và 0 deadlock. Trên 25 điểm tốc độ chung với Phase 1 baseline, Run 2 cho p95 thấp hơn cả hai lần chạy Phase 1 ở toàn bộ 25/25 điểm, còn Run 1 thấp hơn ở 24/25 điểm (giảm từ -8.67% đến -99.92%, nhanh hơn 1,226.5x tại `contention` 400 it/s), chỉ riêng `race` 100 it/s ở Run 1 cao hơn Phase 1 Run 2 đúng +0.40 ms (+5.15%, vẫn thấp hơn Phase 1 Run 1 mức -19.11%).

## Output nhận được ở Phase 2

Hai lần chạy ghi hai bộ output độc lập vào thư mục `results/` của Kaggle, gồm 30 step có đo ở Run 1 (`account` 7, `browse` 7, `book` 3, `contention` 7, `race` 6) và 29 step có đo ở Run 2 (`account` 7, `browse` 7, `book` 3, `contention` 6, `race` 6), cùng 5 thư mục `warmup` và 4 thư mục `login` ở mỗi phiên.

| Thành phần trong `results/` | Quy mô trên hai lần chạy (`Run 1` và `Run 2`) | Vai trò trong báo cáo |
|---|---|---|
| `env.txt` | 2 file (105 dòng mỗi file) ghi commit `6028d40`, CPU `Intel Xeon @ 2.20 GHz`, affinity CPU 0 và 1 đến 3, cờ JVM, tham số PostgreSQL 16.15 và cờ runtime | Xác minh phần cứng và cấu hình nhất quán giữa hai phiên |
| `phase2-evidence.txt` | 2 file (307 dòng ở Run 1, 306 dòng ở Run 2) chứa bảng `pg_stat_wal` và `cinema.booking.db.commit` theo từng step, chỉ số Actuator O1 và 3 kế hoạch `EXPLAIN (ANALYZE, BUFFERS)` cho các index V12 | Bằng chứng trực tiếp cho Issue #44 (P2, P4 và O1) |
| `app.log` | 2 file, mỗi file có 48 dòng JSON thuần lúc khởi động (`48 INFO`, `0 WARN`, `0 ERROR`); không phát sinh cảnh báo JDBC batch hay lỗi ứng dụng suốt 59 step đo | Chứng minh dịch vụ sạch lỗi và sạch cảnh báo khi tranh chấp ghế |
| `<scenario>/<rate>/summary.json` | 59 file JSON (30 ở Run 1, 29 ở Run 2) ghi phân vị độ trễ, throughput, check, dropped và bộ đếm `409` của k6 | Đầu vào cho `report.py` và `charts.py` |
| `<scenario>/<rate>/telemetry.csv` | 59 file CSV lấy mẫu mỗi giây CPU Java, PostgreSQL, k6, `iowait`, Hikari, Tomcat busy, GC pause và PostgreSQL wait | Xác định tầng quá tải đầu tiên ở mỗi step |
| `<scenario>/<rate>/statements.csv` | 59 file CSV ghi tối đa 20 câu SQL có tổng thời gian cao nhất từ `pg_stat_statements` | Đo dịch chuyển chi phí SQL trên đường nóng |
| `<scenario>/<rate>/database.json` | 59 file JSON ghi hiệu số `deadlocks` và `rollbacks` của PostgreSQL | Kiểm chứng 0 deadlock ở mọi mức tải |
| `<scenario>/<rate>/phase2_metrics.json` | 59 file JSON ghi hiệu số `cinema.booking.db.commit` và `pg_stat_wal` theo từng step | Đo tác động của nhóm commit và I/O ghi WAL |
| `<scenario>/<rate>/verification.txt` | 25 file (13 ở Run 1, 12 ở Run 2) đối chiếu HTTP `201`, abandon và `409` với bảng `booked_seat` | Chứng minh không có ghế đặt trùng trên cả hai phiên |
| `charts/*.png` | Vẽ chồng `phase2-run1` và `phase2-run2` qua `loadtest/charts.py` vào 6 file PNG trong `docs/loadtest-phase2/` | Hiển thị trực quan biên dao động giữa hai lần chạy Phase 2 |

## Môi trường và phương pháp đo

Giao thức đo giữ nguyên [ADR 0003](adr/0003-load-test-on-kaggle-without-docker.vi.md) và [ADR 0007](adr/0007-capacity-baseline-by-stepped-arrival-rate-runs.vi.md). Mỗi scenario chạy warm-up 50 it/s không đo, chạy các step 60 giây từ 50 đến tối đa 6,400 it/s theo bội số 2, rồi thử một step ở điểm giữa sau step hỏng đầu tiên. Step bị tính `broke` khi p95 vượt 200 ms, lỗi ngoài dự kiến trên 1%, check dưới 99%, có dropped iteration hoặc tốc độ đạt dưới 95% mục tiêu.

| Hạng mục | Phase 1 baseline (`4d40ac3`, n = 2) | Phase 2 (`6028d40`, Run 1 và Run 2) |
|---|---|---|
| Commit mã nguồn | `4d40ac3add0fa3f8d26e8a2ac8cc4ef5fa138e45` | `6028d401719a1b91993af6e7ca305aec9e5b0269` |
| CPU phần cứng | 4 CPU, Intel Xeon @ 2.20 GHz, 31 GiB RAM | 4 CPU, Intel Xeon @ 2.20 GHz, 31 GiB RAM (L3 55 MiB) trên cả hai phiên |
| CPU affinity | CPU 0 k6; CPU 1 đến 3 app và PostgreSQL | CPU 0 k6; CPU 1 đến 3 app và PostgreSQL |
| Runtime và stack | OpenJDK 21.0.12.1, không JVM flag, Spring Boot 4.0.x | OpenJDK 21.0.12.1, 4 JVM flag (`-Xms1g`, `-Xmx1g`, `+AlwaysPreTouch`, `MaxGCPauseMillis=20`), Spring Boot 4.1.2, Tomcat 11.0.27, Hibernate 7.4.13.Final |
| Cơ sở dữ liệu | PostgreSQL 14.24 mặc định | PostgreSQL 16.15 tinh chỉnh WAL và buffer, thêm `reWriteBatchedInserts=true` |
| Pool và thread | Hikari 10, Tomcat 200 | Hikari 40, Tomcat 40 |
| Kịch bản k6 | Parse JSON ở 5 scenario; `preAllocatedVUs` tới 2,000 | Bỏ parse JSON ở `account.js` và `browse.js` (`responseType: 'none'`), `preAllocatedVUs` tới 2,000 và cập nhật `SLOT_OFFSET` theo `book_slot_span` |
| Cờ nghiệp vụ | Chưa có rate limit, anti-hoarding hay tracing | Tắt rate limit, anti-hoarding, tracing `0.0`, log `WARN` |

<details>
<summary>Metadata của hai phiên Phase 2 trong env.txt và app.log</summary>

| Mục | Phase 2 Run 1 | Phase 2 Run 2 |
|---|---|---|
| Kernel Kaggle | `duongtung1812/kiem-thu-performance-ktpm` | `duongtung1812/kiem-thu-performance-ktpm` |
| Thời điểm khởi động service | `2026-12-07 15:57:21 UTC` (sẵn sàng sau `16.698 s`) | `2026-12-07 17:34:30 UTC` (sẵn sàng sau `17.298 s`) |
| Thời điểm ghi `env.txt` | `2026-12-07 16:38:42 UTC` | `2026-12-07 18:14:47 UTC` |
| Tham số chạy | `GIT_REF=main`, `SCENARIO=all`, `START_RATE=50`, `MAX_RATE=6400`, `DURATION=60s` | Giống Run 1 |
| Cấu hình PostgreSQL | `shared_buffers=1GB`, `effective_cache_size=4GB`, `work_mem=16MB`, `random_page_cost=1.1`, `wal_writer_delay=50ms`, `commit_delay=100`, `commit_siblings=3`, `checkpoint_completion_target=0.9`, `track_io_timing=on`, `track_wal_io_timing=on` | Giống Run 1 |
| Thống kê `app.log` | 48 dòng JSON (48 `INFO`, 0 `WARN`, 0 `ERROR`) | 48 dòng JSON (48 `INFO`, 0 `WARN`, 0 `ERROR`) |

</details>

## Kết quả chi tiết theo từng scenario

### Account

![Biểu đồ chồng của scenario account trên hai lần chạy Phase 2](loadtest-phase2/account.png)

| Run | Mục tiêu it/s | Đạt it/s | RPS | p50 ms | p95 ms | p99 ms | Lỗi | Checks | Dropped | Busy 409 | Kết quả |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Run 1 | 50 | 50.0 | 50.0 | 1.18 | 1.75 | 2.99 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 100 | 100.0 | 100.0 | 0.98 | 1.52 | 2.62 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 200 | 200.0 | 200.0 | 0.84 | 1.33 | 2.64 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 400 | 400.0 | 400.0 | 0.66 | 1.27 | 3.06 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 800 | 800.0 | 800.0 | 0.56 | 2.50 | 10.60 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 1,200 | 1,200.0 | 1,200.0 | 0.60 | 11.00 | 160.16 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 1,600 | 1,596.6 | 1,596.6 | 0.63 | 368.25 | 619.60 | 0.00% | 100.00% | 207 | 0 | broke: p95 > 200 ms, dropped iterations |
| Run 2 | 50 | 50.0 | 50.0 | 1.13 | 1.73 | 2.85 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 100 | 100.0 | 100.0 | 0.92 | 1.50 | 2.61 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 200 | 200.0 | 200.0 | 0.82 | 1.26 | 2.62 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 400 | 400.0 | 400.0 | 0.70 | 1.27 | 3.15 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 800 | 800.0 | 800.0 | 0.67 | 2.57 | 10.56 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 1,200 | 1,200.0 | 1,200.0 | 0.67 | 8.68 | 85.67 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 1,600 | 1,590.1 | 1,590.1 | 0.81 | 516.35 | 871.22 | 0.00% | 100.00% | 596 | 0 | broke: p95 > 200 ms, dropped iterations |

| Đối chiếu Phase 1 và Phase 2 (account) | Phase 1 (R1 / R2) | Phase 2 (R1 / R2) | Thay đổi của Phase 2 so với Phase 1 |
|---|---:|---:|---|
| Max held (it/s) | 1,200 / 1,200 | 1,200 / 1,200 | Giữ nguyên 1,200 it/s (0.00%, 1.00x) trên cả hai phiên |
| First broke (it/s) | 1,600 / 1,600 | 1,600 / 1,600 | Giữ nguyên 1,600 it/s (0.00%, 1.00x) |
| Peak achieved (it/s) | 1,593.2 / 1,596.2 | 1,596.6 / 1,590.1 | +3.4 đến -6.1 it/s (-0.38% đến +0.21%, 1.00x) |
| p95 tại 1,200 it/s (ms) | 177.36 / 96.61 | 11.00 / 8.68 | Giảm 166.36 đến 168.68 ms (-93.80% đến -95.11%, 16.1x đến 20.4x) so với R1; giảm 85.61 đến 87.93 ms (-88.61% đến -91.02%, 8.8x đến 11.1x) so với R2 |
| p95 tại 1,600 it/s (ms) | 734.29 / 706.20 | 368.25 / 516.35 | Giảm 217.94 đến 366.04 ms (-29.68% đến -49.85%) so với R1; giảm 189.85 đến 337.95 ms (-26.88% đến -47.85%) so với R2 |
| Java CPU % tại 1,600 it/s | 129.97 / 135.06 | 71.23 / 76.79 | Giảm 53.18 đến 58.74 đ% (-40.92% đến -45.20%) so với R1; giảm 58.27 đến 63.83 đ% (-43.15% đến -47.26%) so với R2 |
| PostgreSQL CPU % tại 1,600 it/s | 41.35 / 36.83 | 1.03 / 1.42 | Giảm 39.93 đến 40.32 đ% (-96.56% đến -97.50%) so với R1; giảm 35.41 đến 35.80 đ% (-96.13% đến -97.20%) so với R2 |
| Truy vấn `account` tại 1,600 it/s | 95,591 / 95,774 lần (2,123 / 1,847 ms) | 3,610 / 3,841 lần (88 / 121 ms) | Giảm 95.98% đến 96.23% số lần gọi và giảm 93.45% đến 95.85% thời gian DB; xóa 100% `BEGIN READ ONLY` |

Tại 1,200 it/s, cache đọc tài khoản trên `BoundedLruCache` chia shard (`96.57%` và `96.66%` cache hit, chỉ còn 2,471 và 2,403 truy vấn DB) kết hợp đường nóng xác thực JWT tối giản (`FastBearerTokenResolver`, chuỗi filter gọn nhẹ và cache phản hồi byte ở `AccountController.me`) hạ p95 từ 177.36 ms và 96.61 ms ở Phase 1 xuống 11.00 ms và 8.68 ms (-88.61% đến -95.11%). Khi lên 1,600 it/s, Java CPU chỉ tiêu thụ 71.23% và 76.79%, Tomcat bận tối đa 7 và 4 trên 40 thread, Hikari pending bằng 0 và PostgreSQL CPU chỉ dùng 1.03% và 1.42% (3,610 và 3,841 truy vấn, cache hit 96.23% và 95.97%). Điểm nghẽn tại 1,600 it/s chuyển sang tầng mở kết nối TCP phía client khi k6 tạo tới 1,607 và 1,618 VU (`http_req_connecting` p99 đạt 448.93 và 162.76 ms, đỉnh 1,079.02 và 1,083.04 ms), kéo `http_req_waiting` p95 lên 339.03 và 495.97 ms cùng 207 và 596 dropped iteration.

| Telemetry tại 1,600 it/s | Run 1 | Run 2 |
|---|---:|---:|
| Java CPU % | 71.23 | 76.79 |
| PostgreSQL CPU % | 1.03 | 1.42 |
| k6 CPU % | 58.84 | 62.34 |
| iowait % | 0.05 | 0.05 |
| Hikari active / pending đỉnh / acquire ms | 0.07 / 0 / 0.04 | 0.02 / 0 / 0.01 |
| Thread Tomcat bận, đỉnh | 7 | 4 |
| Tổng GC pause ms | 61 | 47 |
| Wait của PostgreSQL (CPU / Lock / LWLock / IO / khác) | 0.00 / 0.00 / 0.00 / 0.00 / 0.00 | 0.00 / 0.00 / 0.00 / 0.00 / 0.00 |
| Deadlock / rollback | 0 / 0 | 0 / 0 |

<details>
<summary>Các câu SQL tốn nhất của account tại 1,600 it/s</summary>

| Run | Số lần gọi | Tổng ms | Trung bình ms | Đoạn truy vấn đã chuẩn hóa |
|---|---:|---:|---:|---|
| Run 1 | 3,610 | 88 | 0.024 | `select id, email, password_hash, full_name, role from account where id = $1` |
| Run 1 | 1 | 0 | 0.164 | `insert into refresh_token (account_id,created_at,expires_at,family_id,replaced_by_token_id,revoked_at,token_hash,id) values ($1,$2,$3,$4,$5,$6,$7,$8)` |
| Run 1 | 1 | 0 | 0.042 | `select id, email, password_hash, full_name, role from account where email = $1` |
| Run 1 | 1 | 0 | 0.002 | `BEGIN` |
| Run 2 | 3,841 | 121 | 0.031 | `select id, email, password_hash, full_name, role from account where id = $1` |
| Run 2 | 1 | 0 | 0.203 | `insert into refresh_token (account_id,created_at,expires_at,family_id,replaced_by_token_id,revoked_at,token_hash,id) values ($1,$2,$3,$4,$5,$6,$7,$8)` |
| Run 2 | 1 | 0 | 0.043 | `select id, email, password_hash, full_name, role from account where email = $1` |
| Run 2 | 1 | 0 | 0.001 | `BEGIN` |

</details>

### Browse

![Biểu đồ chồng của scenario browse trên hai lần chạy Phase 2](loadtest-phase2/browse.png)

| Run | Mục tiêu it/s | Đạt it/s | RPS | p50 ms | p95 ms | p99 ms | Lỗi | Checks | Dropped | Busy 409 | Kết quả |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Run 1 | 50 | 50.0 | 100.0 | 1.18 | 1.70 | 2.92 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 100 | 100.0 | 200.0 | 1.13 | 1.66 | 3.03 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 200 | 200.0 | 400.0 | 0.95 | 1.47 | 3.06 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 400 | 400.0 | 800.0 | 0.83 | 2.26 | 5.20 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 800 | 800.0 | 1,600.0 | 0.89 | 22.17 | 76.06 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 1,200 | 1,200.1 | 2,400.1 | 1.45 | 327.62 | 443.56 | 0.00% | 100.00% | 0 | 0 | broke: p95 > 200 ms |
| Run 1 | 1,600 | 1,451.1 | 2,902.2 | 44.92 | 835.07 | 1,011.06 | 0.00% | 100.00% | 8,872 | 0 | broke: p95 > 200 ms, dropped iterations, achieved < 95% of target |
| Run 2 | 50 | 50.0 | 100.0 | 1.19 | 1.68 | 2.99 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 100 | 100.0 | 200.0 | 1.08 | 1.47 | 3.02 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 200 | 200.0 | 400.0 | 0.98 | 1.45 | 3.10 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 400 | 400.0 | 800.0 | 0.83 | 2.14 | 6.99 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 800 | 800.0 | 1,600.0 | 0.85 | 8.85 | 47.09 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 1,200 | 1,199.1 | 2,398.2 | 1.09 | 313.85 | 411.75 | 0.00% | 100.00% | 58 | 0 | broke: p95 > 200 ms, dropped iterations |
| Run 2 | 1,600 | 1,489.5 | 2,979.1 | 33.85 | 768.40 | 973.40 | 0.00% | 100.00% | 6,629 | 0 | broke: p95 > 200 ms, dropped iterations, achieved < 95% of target |

| Đối chiếu Phase 1 và Phase 2 (browse) | Phase 1 (R1 / R2) | Phase 2 (R1 / R2) | Thay đổi của Phase 2 so với Phase 1 |
|---|---:|---:|---|
| Max held (it/s và RPS) | 400 / 400 (800.2 / 800.1 RPS) | 800 / 800 (1,600.0 / 1,600.0 RPS) | +400 it/s (+800 RPS), tăng +100.00% (2.00x) trên cả hai phiên |
| First broke (it/s) | 600 / 600 | 1,200 / 1,200 | +600 it/s (+100.00%) |
| Peak achieved (it/s) | 426.6 / 433.7 (853.2 / 867.3 RPS) | 1,451.1 / 1,489.5 (2,902.2 / 2,979.1 RPS) | +1,024.5 đến +1,062.9 it/s (+240.16% đến +249.16%, 3.40x đến 3.49x) so với R1; +1,017.4 đến +1,055.8 it/s (+234.59% đến +243.44%, 3.35x đến 3.43x) so với R2 |
| p50 tại 400 it/s (ms) | 48.88 / 38.50 | 0.83 / 0.83 | Giảm 48.05 / 37.67 ms (-98.30% / -97.84%, 58.9x / 46.4x) |
| p95 tại 400 it/s (ms) | 131.54 / 128.44 | 2.26 / 2.14 | Giảm 129.28 / 129.40 ms (-98.28% / -98.37%) so với R1; giảm 126.18 / 126.30 ms (-98.24% / -98.33%) so với R2 |
| p95 tại 800 it/s (ms) | 2,060.38 / 1,920.25 | 22.17 / 8.85 | Giảm 2,038.21 đến 2,051.53 ms (-98.92% đến -99.57%, 92.9x đến 232.8x) so với R1; giảm 1,898.08 đến 1,911.40 ms (-98.85% đến -99.54%, 86.6x đến 217.0x) so với R2 |
| Tốc độ đạt tại 800 it/s | 426.6 / 433.7 it/s (22,350 / 21,823 dropped) | 800.0 / 800.0 it/s (0 / 0 dropped) | +373.4 / +366.3 it/s (+87.53% / +84.46%) và giảm 100.00% dropped |
| Truy vấn bảng `seat` và `showtime` | 16,186 / 15,715 ms tại 600 it/s | 0 / 0 ms tới 1,600 it/s | Biến mất khỏi top SQL (-100.00%); chỉ còn đọc `booked_seat` 0.010 ms/lần |

Browse giữ chắc 800 it/s (1,600.0 RPS, p95 là 22.17 ms ở Run 1 và 8.85 ms ở Run 2), gấp đôi giới hạn 400 it/s của Phase 1. Tại mốc 400 it/s, p95 giảm từ 131.54 ms và 128.44 ms xuống 2.26 ms và 2.14 ms (-98.24% đến -98.37%). Tầng cache của Phase 2 (cache layout phòng chiếu, danh sách suất chiếu theo ngày, bỏ tính ETag trên toàn body tại `/api/showtimes` và dựng mẫu JSON byte sẵn cho sơ đồ ghế) xóa sạch hai truy vấn `seat` và `showtime` khỏi top SQL (giảm 100.00% từ 16,186 ms và 15,715 ms tại 600 it/s ở Phase 1). Ở 1,200 it/s (2,400 RPS), toàn bộ 72,005 và 71,947 lượt truy vấn `booked_seat` chỉ mất 714 ms và 752 ms (0.010 ms mỗi lần), Java CPU dùng 124.20% và 117.78%, Tomcat bận tối đa 3 trên 40 thread, nhưng p95 tăng lên 327.62 ms và 313.85 ms (`connecting` đỉnh 393.02 và 669.41 ms) khi k6 dùng 78.57% và 75.52% trên 1 core đơn.

| Telemetry tại 1,200 it/s | Run 1 | Run 2 |
|---|---:|---:|
| Java CPU % | 124.20 | 117.78 |
| PostgreSQL CPU % | 24.17 | 23.69 |
| k6 CPU % | 78.57 | 75.52 |
| iowait % | 0.02 | 0.03 |
| Hikari active / pending đỉnh / acquire ms | 0.02 / 0 / 0.00 | 0.00 / 0 / 0.00 |
| Thread Tomcat bận, đỉnh | 3 | 3 |
| Tổng GC pause ms | 81 | 68 |
| Wait của PostgreSQL (CPU / Lock / LWLock / IO / khác) | 0.02 / 0.00 / 0.00 / 0.00 / 0.12 | 0.04 / 0.00 / 0.00 / 0.00 / 0.06 |
| Deadlock / rollback | 0 / 0 | 0 / 0 |

<details>
<summary>Các câu SQL tốn nhất của browse tại 1,200 it/s</summary>

| Run | Số lần gọi | Tổng ms | Trung bình ms | Đoạn truy vấn đã chuẩn hóa |
|---|---:|---:|---:|---|
| Run 1 | 72,005 | 714 | 0.010 | `select s.seat_id, b.status from booked_seat s join booking b on b.id = s.booking_id where s.showtime_id = $1 and (b.status in ('CONFIRMED', 'REFUNDED') or (b.status = 'PENDING' and b.expires_at > $2))` |
| Run 1 | 1 | 0 | 0.191 | `insert into refresh_token (account_id,created_at,expires_at,family_id,replaced_by_token_id,revoked_at,token_hash,id) values ($1,$2,$3,$4,$5,$6,$7,$8)` |
| Run 1 | 1 | 0 | 0.033 | `select id, email, password_hash, full_name, role from account where email = $1` |
| Run 2 | 71,947 | 752 | 0.010 | `select s.seat_id, b.status from booked_seat s join booking b on b.id = s.booking_id where s.showtime_id = $1 and (b.status in ('CONFIRMED', 'REFUNDED') or (b.status = 'PENDING' and b.expires_at > $2))` |
| Run 2 | 1 | 1 | 0.734 | `insert into refresh_token (account_id,created_at,expires_at,family_id,replaced_by_token_id,revoked_at,token_hash,id) values ($1,$2,$3,$4,$5,$6,$7,$8)` |
| Run 2 | 1 | 0 | 0.043 | `select id, email, password_hash, full_name, role from account where email = $1` |

</details>

### Book

![Biểu đồ chồng của scenario book trên hai lần chạy Phase 2](loadtest-phase2/book.png)

| Run | Mục tiêu it/s | Đạt it/s | RPS | p50 ms | p95 ms | p99 ms | Lỗi | Checks | Dropped | Busy 409 | Kết quả |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Run 1 | 50 | 50.0 | 100.0 | 5.01 | 6.69 | 13.46 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 75 | 75.0 | 150.0 | 4.81 | 6.95 | 25.50 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 100 | 99.1 | 198.2 | 4.80 | 7.34 | 152.65 | 0.00% | 100.00% | 56 | 0 | broke: dropped iterations |
| Run 2 | 50 | 50.0 | 100.0 | 5.00 | 6.35 | 12.95 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 75 | 75.0 | 150.0 | 4.92 | 7.07 | 19.00 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 100 | 99.4 | 198.8 | 4.65 | 6.40 | 82.83 | 0.00% | 100.00% | 36 | 0 | broke: dropped iterations |

| Đối chiếu Phase 1 và Phase 2 (book) | Phase 1 (R1 / R2) | Phase 2 (R1 / R2) | Thay đổi của Phase 2 so với Phase 1 |
|---|---:|---:|---|
| Max held (it/s và RPS) | 50 / none (100.0 RPS / hỏng ở 50) | 75 / 75 (150.0 / 150.0 RPS) | +25 it/s (+50 RPS, +50.00%, 1.50x) so với R1; chuyển từ none lên 75 it/s ở R2 |
| First broke (it/s) | 75 / 50 | 100 / 100 | +25 it/s (+33.33%) so với R1; +50 it/s (+100.00%) so với R2 |
| Peak achieved (it/s) | 98.7 / 50.0 (197.3 / 99.9 RPS) | 99.1 / 99.4 (198.2 / 198.8 RPS) | +0.4 đến +0.7 it/s (+0.39% đến +0.71%, 1.00x đến 1.01x) so với R1; +49.1 đến +49.4 it/s (+98.17% đến +98.80%, 1.98x đến 1.99x) so với R2 |
| p95 tại 50 it/s (ms) | 9.89 / 8.28 | 6.69 / 6.35 | Giảm 3.20 / 3.54 ms (-32.36% / -35.79%) so với R1; giảm 1.59 / 1.93 ms (-19.20% / -23.31%) so với R2 |
| p99 tại 50 it/s (ms) | 19.50 / 83.75 | 13.46 / 12.95 | Giảm 6.04 / 6.55 ms (-30.97% / -33.59%) so với R1; giảm 70.29 / 70.80 ms (-83.93% / -84.54%, 6.2x đến 6.5x) so với R2 |
| p95 tại 75 it/s (ms) | 9.29 / không đo | 6.95 / 7.07 | Giảm 2.34 / 2.22 ms (-25.19% / -23.90%) và xóa 1 dropped (-100.00%) so với R1 |
| p95 tại 100 it/s (ms) | 9.83 / không đo | 7.34 / 6.40 | Giảm 2.49 / 3.43 ms (-25.33% / -34.89%) và giảm 24 / 44 dropped (-30.00% / -55.00%) so với R1 |
| Check đạt trên toàn bộ step | 99.98% đến 100.00% | 100.00% / 100.00% | Cập nhật `SLOT_OFFSET` theo `book_slot_span` xóa hết lỗi trùng 1 ghế (`409`) ở đầu mọi step |

Book giữ chắc 75 it/s (150.0 RPS, p95 chỉ 6.95 ms và 7.07 ms, 0 dropped) ở cả hai phiên, vượt mức 50 it/s của Phase 1 Run 1 (+50.00%) và khắc phục hẳn trạng thái hỏng ở 50 it/s của Phase 1 Run 2 (p99 giảm từ 83.75 ms xuống 13.46 và 12.95 ms cùng 0 dropped). Việc cập nhật `SLOT_OFFSET` theo `book_slot_span` giúp tỷ lệ check của toàn bộ 6 step trên cả hai phiên đạt `100.00%`. Trên đường nóng SQL, Phase 2 gộp `FOR SHARE` và insert đặt chỗ thành 1-CTE giữ ghế, bỏ dọn `delete` lười khi không có xung đột (`calls = 0` trong `book`) và gộp truy vấn thanh toán thành 1 CTE, giữ thời gian mỗi CTE ở mức 0.307 đến 0.317 ms tại 100 it/s. Ở 100 it/s, p95 chỉ 7.34 và 6.40 ms cùng CPU dưới 27%, nhưng độ trễ đồng bộ ghi WAL trung bình 3.018 và 2.856 ms mỗi commit (`wal_sync_time` chiếm `80.5%` đến `86.1%` tổng thời gian commit ở cả hai phiên, `iowait` 17.85% và 17.24%) làm rơi 56 và 36 iteration.

| Telemetry tại 100 it/s | Run 1 | Run 2 |
|---|---:|---:|
| Java CPU % | 26.11 | 26.25 |
| PostgreSQL CPU % | 19.17 | 18.27 |
| k6 CPU % | 18.74 | 18.04 |
| iowait % | 17.85 | 17.24 |
| Hikari active / pending đỉnh / acquire ms | 0.71 / 0 / 0.00 | 0.64 / 0 / 0.01 |
| Thread Tomcat bận, đỉnh | 4 | 4 |
| Tổng GC pause ms | 8 | 9 |
| Wait của PostgreSQL (CPU / Lock / LWLock / IO / khác) | 0.11 / 0.00 / 0.00 / 0.51 / 0.09 | 0.09 / 0.00 / 0.00 / 0.53 / 0.05 |
| Deadlock / rollback | 0 / 0 | 0 / 0 |

<details>
<summary>Các câu SQL tốn nhất của book tại 100 it/s</summary>

| Run | Số lần gọi | Tổng ms | Trung bình ms | Đoạn truy vấn đã chuẩn hóa |
|---|---:|---:|---:|---|
| Run 1 | 5,945 | 1,882 | 0.317 | `with st as ( select status from showtime where id = $1 for share ), ins_booking as ( insert into booking (id, customer_id, showtime_id, status, created_at, expires_at) select $2, $3, $4, $5, $6, $7 from st where st.status <> 'CANCELLED' returning id ), ins_seats as ( insert into booked_seat (booking_id, showtime_id, seat_id, price) select b.id, $8, s.seat_id, s.price from ins_booking b cross join unnest(cast($9 as uuid[]), cast($10 as bigint[])) as s(seat_id, price) ) select status from st` |
| Run 1 | 5,945 | 1,824 | 0.307 | `WITH updated AS ( UPDATE booking SET status = 'CONFIRMED' WHERE id = $1 AND customer_id = $2 AND status = 'PENDING' AND expires_at > $3 RETURNING id, customer_id, showtime_id, created_at, expires_at ), seats AS ( SELECT seat_id, price FROM booked_seat WHERE booking_id = $4 ), ins_tx AS ( INSERT INTO payment_transaction (id, booking_id, customer_id, type, status, amount, idempotency_key, created_at, updated_at) SELECT $5, u.id, u.customer_id, 'PAYMENT', 'COMPLETED', coalesce((SELECT sum(price) FROM seats), 0), cast($6 as text), $7, $8 FROM updated u ) SELECT u.id, u.customer_id, u.showtime_id, u.created_at, u.expires_at, s.seat_id, s.price FROM updated u LEFT JOIN seats s ON true` |
| Run 1 | 11,891 | 17 | 0.001 | `BEGIN` |
| Run 2 | 5,965 | 1,875 | 0.314 | `with st as ( select status from showtime where id = $1 for share ), ins_booking as ( insert into booking (id, customer_id, showtime_id, status, created_at, expires_at) select $2, $3, $4, $5, $6, $7 from st where st.status <> 'CANCELLED' returning id ), ins_seats as ( insert into booked_seat (booking_id, showtime_id, seat_id, price) select b.id, $8, s.seat_id, s.price from ins_booking b cross join unnest(cast($9 as uuid[]), cast($10 as bigint[])) as s(seat_id, price) ) select status from st` |
| Run 2 | 5,965 | 1,841 | 0.309 | `WITH updated AS ( UPDATE booking SET status = 'CONFIRMED' WHERE id = $1 AND customer_id = $2 AND status = 'PENDING' AND expires_at > $3 RETURNING id, customer_id, showtime_id, created_at, expires_at ), seats AS ( SELECT seat_id, price FROM booked_seat WHERE booking_id = $4 ), ins_tx AS ( INSERT INTO payment_transaction (id, booking_id, customer_id, type, status, amount, idempotency_key, created_at, updated_at) SELECT $5, u.id, u.customer_id, 'PAYMENT', 'COMPLETED', coalesce((SELECT sum(price) FROM seats), 0), cast($6 as text), $7, $8 FROM updated u ) SELECT u.id, u.customer_id, u.showtime_id, u.created_at, u.expires_at, s.seat_id, s.price FROM updated u LEFT JOIN seats s ON true` |
| Run 2 | 11,931 | 17 | 0.001 | `BEGIN` |

</details>

### Contention

![Biểu đồ chồng của scenario contention trên hai lần chạy Phase 2](loadtest-phase2/contention.png)

| Run | Mục tiêu it/s | Đạt it/s | RPS | p50 ms | p95 ms | p99 ms | Lỗi | Checks | Dropped | Busy 409 | Kết quả |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Run 1 | 50 | 50.0 | 50.0 | 3.47 | 4.40 | 5.75 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 100 | 100.0 | 100.0 | 3.26 | 4.21 | 5.64 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 200 | 200.0 | 200.0 | 2.88 | 4.27 | 6.27 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 400 | 400.0 | 400.0 | 2.81 | 5.18 | 13.68 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 800 | 800.0 | 800.0 | 3.06 | 100.95 | 200.02 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 1,200 | 1,163.3 | 1,163.3 | 36.04 | 1,095.60 | 1,332.10 | 0.00% | 100.00% | 2,197 | 0 | broke: p95 > 200 ms, dropped iterations |
| Run 1 | 1,600 | 1,232.7 | 1,232.7 | 1,420.42 | 2,624.16 | 2,830.88 | 0.00% | 100.00% | 22,046 | 0 | broke: p95 > 200 ms, dropped iterations, achieved < 95% of target |
| Run 2 | 50 | 50.0 | 50.0 | 3.42 | 4.40 | 5.76 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 100 | 100.0 | 100.0 | 3.32 | 4.77 | 5.82 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 200 | 200.0 | 200.0 | 3.67 | 5.84 | 7.77 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 400 | 400.0 | 400.0 | 3.65 | 7.95 | 29.56 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 600 | 600.0 | 600.0 | 3.61 | 20.68 | 83.71 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 800 | 800.0 | 800.0 | 5.13 | 392.26 | 710.36 | 0.00% | 100.00% | 0 | 0 | broke: p95 > 200 ms |

| Đối chiếu Phase 1 và Phase 2 (contention) | Phase 1 (R1 / R2) | Phase 2 (R1 / R2) | Thay đổi của Phase 2 so với Phase 1 |
|---|---:|---:|---|
| Max held (it/s) | 200 / 400 | 800 / 600 | +600 / +400 it/s (4.00x / 3.00x) so với R1; +400 / +200 it/s (2.00x / 1.50x) so với R2 |
| First broke (it/s) | 300 / 600 | 1,200 / 800 | +900 / +500 it/s (4.00x / 2.67x) so với R1; +600 / +200 it/s (2.00x / 1.33x) so với R2 |
| Peak achieved (it/s) | 345.8 / 426.2 | 1,232.7 / 800.0 | +886.9 / +454.2 it/s (+256.48% / +131.35%, 3.56x / 2.31x) so với R1; +806.5 / +373.8 it/s (+189.23% / +87.71%, 2.89x / 1.88x) so với R2 |
| p95 tại 200 it/s (ms) | 16.63 / 9.14 | 4.27 / 5.84 | Giảm 12.36 / 10.79 ms (-74.32% / -64.88%) so với R1; giảm 4.87 / 3.30 ms (-53.28% / -36.11%) so với R2 |
| p95 tại 400 it/s (ms) | 6,353.35 / 83.67 | 5.18 / 7.95 | Giảm 6,348.17 / 6,345.40 ms (-99.92% / -99.87%, 1,226.5x / 799.2x) so với R1; giảm 78.49 / 75.72 ms (-93.81% / -90.50%, 16.2x / 10.5x) so với R2 |
| p95 tại 800 it/s (ms) | không đo / 5,620.68 | 100.95 / 392.26 | Giảm 5,519.73 / 5,228.42 ms (-98.20% / -93.02%, 55.7x / 14.3x) so với R2 |
| Phản hồi `409` tại 800 it/s | không đo / 25,565 (22,426 dropped) | 47,991 / 47,992 (0 / 0 dropped) | +22,426 / +22,427 phản hồi (+87.72% / +87.73%, 1.88x) và giảm 100.00% dropped so với R2 |
| `findOccupiedSeats` tại 800 it/s (ms/lần) | 6.646 (300 it/s) / 2.825 (600 it/s) | 0.032 / 0.045 | Giảm 99.52% / 99.32% (207.7x / 147.7x) so với R1; giảm 98.87% / 98.41% (88.3x / 62.8x) so với R2 |

Contention giữ được 800 it/s (`p95 = 100.95 ms`) ở Run 1 và 600 it/s (`p95 = 20.68 ms`) ở Run 2, vượt 200 it/s của Phase 1 Run 1 (gấp 4.00x và 3.00x) cùng 400 it/s của Phase 1 Run 2 (gấp 2.00x và 1.50x). Ở 400 it/s, p95 giảm từ 6,353.35 ms (Phase 1 Run 1) xuống 5.18 và 7.95 ms (-99.92% và -99.87%, nhanh hơn 1,226.5x và 799.2x) và xóa toàn bộ 3,251 dropped iteration. Cơ chế đọc trực tiếp tập ghế yêu cầu bằng toán tử `= any` trên index V12, gộp `FOR SHARE` vào fast CTE và chỉ chạy truy vấn kiểm tra hoặc dọn khi phát sinh xung đột loại bỏ hoàn toàn `select ... for share` và `delete from booking` khỏi top SQL khi tranh chấp 10 ghế cố định. Tại 800 it/s, `findOccupiedSeats` tốn 1,439 ms (0.032 ms/lần) ở Run 1 và 2,004 ms (0.045 ms/lần) ở Run 2 cho 44,406 và 44,417 lần gọi, giảm 97.07% đến 98.49% tổng thời gian DB so với Phase 1 dù lượng `409` xử lý xong tăng gần gấp đôi. Toàn bộ 13 step của hai phiên đều qua kiểm tra SQL với đúng 10 dòng `booked_seat` và 0 ghế trùng.

| Telemetry tại step hỏng đầu tiên | Run 1 tại 1,200 it/s | Run 2 tại 800 it/s |
|---|---:|---:|
| Java CPU % | 123.17 | 112.13 |
| PostgreSQL CPU % | 137.98 | 103.89 |
| k6 CPU % | 72.36 | 62.40 |
| iowait % | 0.29 | 0.69 |
| Hikari active / pending đỉnh / acquire ms | 14.02 / 0 / 0.00 | 4.06 / 0 / 0.00 |
| Thread Tomcat bận, đỉnh | 40 | 30 |
| Tổng GC pause ms | 111 | 97 |
| Wait của PostgreSQL (CPU / Lock / LWLock / IO / khác) | 1.16 / 0.00 / 0.39 / 0.00 / 0.43 | 0.55 / 0.00 / 0.08 / 0.00 / 0.20 |
| Deadlock / rollback | 0 / 70,006 | 0 / 47,765 |

<details>
<summary>Các câu SQL tốn nhất của contention tại step hỏng đầu tiên</summary>

| Run | Số lần gọi | Tổng ms | Trung bình ms | Đoạn truy vấn đã chuẩn hóa |
|---|---:|---:|---:|---|
| Run 1 (1,200 it/s) | 65,299 | 3,922 | 0.060 | `select s.seat_id from booked_seat s join booking b on b.id = s.booking_id where s.showtime_id = $1 and s.seat_id = any ($2) and (b.status in ('CONFIRMED', 'REFUNDED') or (b.status = 'PENDING' and b.expires_at > $3))` |
| Run 1 (1,200 it/s) | 10 | 112 | 11.229 | `with st as ( select status from showtime where id = $1 for share ), ins_booking as ( insert into booking (id, customer_id, showtime_id, status, created_at, expires_at) select $2, $3, $4, $5, $6, $7 from st where st.status <> 'CANCELLED' returning id ), ins_seats as ( insert into booked_seat (booking_id, showtime_id, seat_id, price) select b.id, $8, s.seat_id, s.price from ins_booking b cross join unnest(cast($9 as uuid[]), cast($10 as bigint[])) as s(seat_id, price) ) select status from st` |
| Run 1 (1,200 it/s) | 4,489 | 99 | 0.022 | `select b.id from booking b where b.customer_id = $1 and b.status = 'PENDING' and b.expires_at > $2 limit 1` |
| Run 2 (800 it/s) | 44,417 | 2,004 | 0.045 | `select s.seat_id from booked_seat s join booking b on b.id = s.booking_id where s.showtime_id = $1 and s.seat_id = any ($2) and (b.status in ('CONFIRMED', 'REFUNDED') or (b.status = 'PENDING' and b.expires_at > $3))` |
| Run 2 (800 it/s) | 3,575 | 96 | 0.027 | `select b.id from booking b where b.customer_id = $1 and b.status = 'PENDING' and b.expires_at > $2 limit 1` |
| Run 2 (800 it/s) | 48,003 | 54 | 0.001 | `BEGIN` |

</details>

<details>
<summary>Kiểm tra SQL theo từng step của contention (13/13 PASS)</summary>

| Run | Mục tiêu | 201 đã tạo | Đã bỏ | Tổng 409 | Ghế đã có người lấy | Pending | Busy | Trống lại | Dòng đã đặt | Trùng | Kết quả |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Run 1 | 50 | 10 | 0 | 2,991 | 1,845 | 1,146 | 0 | 0 | 10 | 0 | PASS |
| Run 1 | 100 | 10 | 0 | 5,991 | 4,245 | 1,746 | 0 | 0 | 10 | 0 | PASS |
| Run 1 | 200 | 10 | 0 | 11,991 | 9,645 | 2,346 | 0 | 0 | 10 | 0 | PASS |
| Run 1 | 400 | 10 | 0 | 23,991 | 21,042 | 2,949 | 0 | 0 | 10 | 0 | PASS |
| Run 1 | 800 | 10 | 0 | 47,991 | 44,406 | 3,585 | 0 | 0 | 10 | 0 | PASS |
| Run 1 | 1,200 | 10 | 0 | 69,788 | 65,299 | 4,489 | 0 | 0 | 10 | 0 | PASS |
| Run 1 | 1,600 | 10 | 0 | 73,953 | 71,337 | 2,616 | 0 | 0 | 10 | 0 | PASS |
| Run 2 | 50 | 10 | 0 | 2,991 | 1,845 | 1,146 | 0 | 0 | 10 | 0 | PASS |
| Run 2 | 100 | 10 | 0 | 5,991 | 4,245 | 1,746 | 0 | 0 | 10 | 0 | PASS |
| Run 2 | 200 | 10 | 0 | 11,991 | 9,643 | 2,348 | 0 | 0 | 10 | 0 | PASS |
| Run 2 | 400 | 10 | 0 | 23,991 | 21,044 | 2,947 | 0 | 0 | 10 | 0 | PASS |
| Run 2 | 600 | 10 | 0 | 35,991 | 31,819 | 4,172 | 0 | 0 | 10 | 0 | PASS |
| Run 2 | 800 | 10 | 0 | 47,992 | 44,417 | 3,575 | 0 | 0 | 10 | 0 | PASS |

</details>

### Race

![Biểu đồ chồng của scenario race trên hai lần chạy Phase 2](loadtest-phase2/race.png)

| Run | Mục tiêu it/s | Đạt it/s | RPS | p50 ms | p95 ms | p99 ms | Lỗi | Checks | Dropped | Busy 409 | Kết quả |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Run 1 | 50 | 50.0 | 50.0 | 5.26 | 6.98 | 8.27 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 100 | 100.0 | 100.0 | 4.97 | 8.17 | 10.85 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 200 | 200.0 | 200.0 | 5.05 | 8.85 | 12.16 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 400 | 400.0 | 400.0 | 5.58 | 11.95 | 19.51 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 600 | 600.0 | 600.0 | 7.79 | 26.76 | 75.67 | 0.00% | 100.00% | 0 | 7 | held |
| Run 1 | 800 | 799.4 | 799.4 | 17.02 | 220.94 | 383.77 | 0.00% | 100.00% | 0 | 188 | broke: p95 > 200 ms |
| Run 2 | 50 | 50.0 | 50.0 | 5.45 | 7.27 | 8.44 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 100 | 100.0 | 100.0 | 4.86 | 6.65 | 9.04 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 200 | 200.0 | 200.0 | 5.06 | 8.70 | 12.28 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 400 | 400.0 | 400.0 | 5.76 | 13.12 | 25.52 | 0.00% | 100.00% | 0 | 1 | held |
| Run 2 | 600 | 600.0 | 600.0 | 6.99 | 21.05 | 54.84 | 0.00% | 100.00% | 0 | 2 | held |
| Run 2 | 800 | 800.0 | 800.0 | 13.10 | 204.19 | 324.34 | 0.00% | 100.00% | 0 | 111 | broke: p95 > 200 ms |

| Đối chiếu Phase 1 và Phase 2 (race) | Phase 1 (R1 / R2) | Phase 2 (R1 / R2) | Thay đổi của Phase 2 so với Phase 1 |
|---|---:|---:|---|
| Max held (it/s) | 200 / 300 | 600 / 600 | +400 it/s (+200.00%, 3.00x) so với R1; +300 it/s (+100.00%, 2.00x) so với R2 |
| First broke (it/s) | 300 / 400 | 800 / 800 | +500 it/s (+166.67%, 2.67x) so với R1; +400 it/s (+100.00%, 2.00x) so với R2 |
| Peak achieved (it/s) | 324.4 / 397.2 | 799.4 / 800.0 | +475.0 / +475.6 it/s (+146.43% / +146.61%, 2.46x / 2.47x) so với R1; +402.2 / +402.8 it/s (+101.26% / +101.41%, 2.01x) so với R2 |
| p95 tại 200 it/s (ms) | 15.52 / 10.90 | 8.85 / 8.70 | Giảm 6.67 / 6.82 ms (-42.98% / -43.94%) so với R1; giảm 2.05 / 2.20 ms (-18.81% / -20.18%) so với R2 |
| p95 tại 400 it/s (ms) | 8,009.27 / 1,522.60 | 11.95 / 13.12 | Giảm 7,997.32 / 7,996.15 ms (-99.85% / -99.84%, 670.2x / 610.5x) so với R1; giảm 1,510.65 / 1,509.48 ms (-99.22% / -99.14%, 127.4x / 116.1x) so với R2 |
| Dropped tại 400 it/s | 4,540 / 167 | 0 / 0 | Giảm 4,540 / 167 (-100.00%) |
| Goodput `201` tại 400 it/s | 206 / 873 đơn | 7,120 / 6,849 đơn | +6,914 / +6,643 đơn (+3,356.31% / +3,224.76%, 34.56x / 33.25x) so với R1; +6,247 / +5,976 đơn (+715.58% / +684.54%, 8.16x / 7.85x) so với R2 |
| `findOccupiedSeats` tại 400 it/s | không đo / 51,148 ms (2.228 ms/lần) | 550 ms (0.033 ms) / 547 ms (0.032 ms) | Giảm 50,598 / 50,601 ms (-98.92% / -98.93%) và nhanh hơn 67.5x / 69.6x mỗi lần gọi so với R2 |

Cả hai lần chạy race đều giữ chắc 600 it/s (p95 chỉ 26.76 và 21.05 ms, hoàn tất 6,078 và 6,351 đơn `201`), gấp 3.00x Phase 1 Run 1 (+400 it/s) và gấp 2.00x Phase 1 Run 2 (+300 it/s). Ở 400 it/s, nơi Phase 1 nghẽn với p95 8,009.27 và 1,522.60 ms cùng 4,540 và 167 dropped iteration, Phase 2 hạ p95 xuống 11.95 và 13.12 ms (-99.14% đến -99.85%) và đưa goodput `201` lên 7,120 và 6,849 đơn (gấp 34.56x / 33.25x Run 1 và 8.16x / 7.85x Run 2). Tại 800 it/s, truy vấn dọn hold hết hạn (`with doomed as ...`) chỉ chạy 2,125 lần (218 ms, 0.102 ms/lần) ở Run 1 và 1,486 lần (97 ms, 0.065 ms/lần) ở Run 2 khi gặp va chạm, thay vì chạy vô điều kiện trên mọi lượt gọi như Phase 1 (18,001 lần tốn 5,016 ms ở 300 it/s Run 1 và 23,834 lần tốn 7,308 ms ở 400 it/s Run 2). Tuy nhiên, ở 800 it/s khi 8,236 và 9,834 giao dịch commit đồng thời giữ khóa dòng `showtime` (commit trung bình 5.373 và 4.732 ms), trung bình 4.71 và 4.94 backend chờ Lock và phát sinh 188 và 111 phản hồi `busy 409`, kéo p95 vượt nhẹ ngưỡng 200 ms lên 220.94 và 204.19 ms với 0 dropped. Toàn bộ 12 step qua kiểm tra SQL với 0 ghế trùng và 0 deadlock.

| Telemetry tại 800 it/s | Run 1 | Run 2 |
|---|---:|---:|
| Java CPU % | 105.00 | 102.90 |
| PostgreSQL CPU % | 117.47 | 110.62 |
| k6 CPU % | 59.08 | 58.82 |
| iowait % | 6.10 | 7.46 |
| Hikari active / pending đỉnh / acquire ms | 9.87 / 0 / 0.00 | 7.38 / 0 / 0.00 |
| Thread Tomcat bận, đỉnh | 40 | 40 |
| Tổng GC pause ms | 74 | 57 |
| Wait của PostgreSQL (CPU / Lock / LWLock / IO / khác) | 0.67 / 4.71 / 0.79 / 0.50 / 0.10 | 0.58 / 4.94 / 0.65 / 0.58 / 0.25 |
| Deadlock / rollback | 0 / 45,670 | 0 / 44,317 |

<details>
<summary>Các câu SQL tốn nhất của race tại 800 it/s</summary>

| Run | Số lần gọi | Tổng ms | Trung bình ms | Đoạn truy vấn đã chuẩn hóa |
|---|---:|---:|---:|---|
| Run 1 | 4,038 | 21,612 | 5.352 | `with st as ( select status from showtime where id = $1 for share ), ins_booking as ( insert into booking (id, customer_id, showtime_id, status, created_at, expires_at) select $2, $3, $4, $5, $6, $7 from st where st.status <> 'CANCELLED' returning id ), ins_seats as ( insert into booked_seat (booking_id, showtime_id, seat_id, price) select b.id, $8, s.seat_id, s.price from ins_booking b cross join unnest(cast($9 as uuid[]), cast($10 as bigint[])) as s(seat_id, price) ) select status from st` |
| Run 1 | 45,972 | 2,237 | 0.049 | `select s.seat_id from booked_seat s join booking b on b.id = s.booking_id where s.showtime_id = $1 and s.seat_id = any ($2) and (b.status in ('CONFIRMED', 'REFUNDED') or (b.status = 'PENDING' and b.expires_at > $3))` |
| Run 1 | 80 | 1,101 | 13.762 | `with ins_booking as ( insert into booking (id, customer_id, showtime_id, status, created_at, expires_at) values ($1, $2, $3, $4, $5, $6) returning id ) insert into booked_seat (booking_id, showtime_id, seat_id, price) select b.id, $7, s.seat_id, s.price from ins_booking b cross join unnest(cast($8 as uuid[]), cast($9 as bigint[])) as s(seat_id, price)` |
| Run 1 | 4,118 | 666 | 0.162 | `delete from booking where id = $1 and customer_id = $2 and status = 'PENDING'` |
| Run 1 | 2,125 | 254 | 0.119 | `select status from showtime where id = $1 for share` |
| Run 1 | 2,125 | 218 | 0.102 | `with doomed as ( select id from booking where customer_id = $1 and status = $6 and expires_at <= $2 union select b.id from booked_seat s join booking b on b.id = s.booking_id where s.showtime_id = $3 and s.seat_id = any ($4) and b.status = $7 and b.expires_at <= $5 ) delete from booking where id in (select id from doomed)` |
| Run 2 | 4,858 | 19,765 | 4.069 | `with st as ( select status from showtime where id = $1 for share ), ins_booking as ( insert into booking (id, customer_id, showtime_id, status, created_at, expires_at) select $2, $3, $4, $5, $6, $7 from st where st.status <> 'CANCELLED' returning id ), ins_seats as ( insert into booked_seat (booking_id, showtime_id, seat_id, price) select b.id, $8, s.seat_id, s.price from ins_booking b cross join unnest(cast($9 as uuid[]), cast($10 as bigint[])) as s(seat_id, price) ) select status from st` |
| Run 2 | 44,570 | 1,904 | 0.043 | `select s.seat_id from booked_seat s join booking b on b.id = s.booking_id where s.showtime_id = $1 and s.seat_id = any ($2) and (b.status in ('CONFIRMED', 'REFUNDED') or (b.status = 'PENDING' and b.expires_at > $3))` |
| Run 2 | 4,917 | 716 | 0.146 | `delete from booking where id = $1 and customer_id = $2 and status = 'PENDING'` |
| Run 2 | 59 | 644 | 10.917 | `with ins_booking as ( insert into booking (id, customer_id, showtime_id, status, created_at, expires_at) values ($1, $2, $3, $4, $5, $6) returning id ) insert into booked_seat (booking_id, showtime_id, seat_id, price) select b.id, $7, s.seat_id, s.price from ins_booking b cross join unnest(cast($8 as uuid[]), cast($9 as bigint[])) as s(seat_id, price)` |
| Run 2 | 1,486 | 112 | 0.075 | `select status from showtime where id = $1 for share` |
| Run 2 | 1,486 | 97 | 0.065 | `with doomed as ( select id from booking where customer_id = $1 and status = $6 and expires_at <= $2 union select b.id from booked_seat s join booking b on b.id = s.booking_id where s.showtime_id = $3 and s.seat_id = any ($4) and b.status = $7 and b.expires_at <= $5 ) delete from booking where id in (select id from doomed)` |

</details>

<details>
<summary>Kiểm tra SQL theo từng step của race (12/12 PASS)</summary>

| Run | Mục tiêu | 201 đã tạo | Đã bỏ | Tổng 409 | Ghế đã có người lấy | Pending | Busy | Trống lại | Dòng đã đặt | Trùng | Kết quả |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Run 1 | 50 | 2,995 | 2,995 | 6 | 6 | 0 | 0 | 0 | 0 | 0 | PASS |
| Run 1 | 100 | 5,871 | 5,871 | 130 | 130 | 0 | 0 | 0 | 0 | 0 | PASS |
| Run 1 | 200 | 7,132 | 7,132 | 4,869 | 4,869 | 0 | 0 | 0 | 0 | 0 | PASS |
| Run 1 | 400 | 7,120 | 7,120 | 16,881 | 16,881 | 0 | 0 | 0 | 0 | 0 | PASS |
| Run 1 | 600 | 6,078 | 6,078 | 29,923 | 29,916 | 0 | 7 | 0 | 0 | 0 | PASS |
| Run 1 | 800 | 4,118 | 4,118 | 43,847 | 43,659 | 0 | 188 | 0 | 0 | 0 | PASS |
| Run 2 | 50 | 2,995 | 2,995 | 6 | 6 | 0 | 0 | 0 | 0 | 0 | PASS |
| Run 2 | 100 | 5,928 | 5,928 | 73 | 73 | 0 | 0 | 0 | 0 | 0 | PASS |
| Run 2 | 200 | 7,146 | 7,146 | 4,855 | 4,855 | 0 | 0 | 0 | 0 | 0 | PASS |
| Run 2 | 400 | 6,849 | 6,849 | 17,152 | 17,151 | 0 | 1 | 0 | 0 | 0 | PASS |
| Run 2 | 600 | 6,351 | 6,351 | 29,650 | 29,648 | 0 | 2 | 0 | 0 | 0 | PASS |
| Run 2 | 800 | 4,917 | 4,917 | 43,084 | 42,973 | 0 | 111 | 0 | 0 | 0 | PASS |

</details>

## So sánh chi tiết số liệu Phase 1 (`4d40ac3`) và Phase 2 (`6028d40`)

### Thông lượng bền vững, ngưỡng hỏng và trần bão hòa

Bảng dưới tổng hợp mức tăng tuyệt đối (`+it/s`), tăng tương đối (`%`) và hệ số gấp (`x`) của hai lần chạy Phase 2 khi so trực tiếp với từng lần chạy Phase 1 baseline (`n = 2`).

| Scenario | Chỉ tiêu (it/s) | Phase 1 (R1 / R2) | Phase 2 (R1 / R2) | Hơn Phase 1 Run 1 (tuyệt đối, %, gấp) | Hơn Phase 1 Run 2 (tuyệt đối, %, gấp) |
|---|---|---:|---:|---|---|
| account | Max held | 1,200 / 1,200 | 1,200 / 1,200 | 0 / 0 (0.00%, 1.00x) | 0 / 0 (0.00%, 1.00x) |
| account | First broke | 1,600 / 1,600 | 1,600 / 1,600 | 0 / 0 (0.00%, 1.00x) | 0 / 0 (0.00%, 1.00x) |
| account | Peak achieved | 1,593.2 / 1,596.2 | 1,596.6 / 1,590.1 | +3.4 / -3.1 (+0.21% / -0.19%, 1.00x) | +0.4 / -6.1 (+0.02% / -0.38%, 1.00x) |
| browse | Max held | 400 / 400 | 800 / 800 | +400 / +400 (+100.00%, 2.00x) | +400 / +400 (+100.00%, 2.00x) |
| browse | First broke | 600 / 600 | 1,200 / 1,200 | +600 / +600 (+100.00%, 2.00x) | +600 / +600 (+100.00%, 2.00x) |
| browse | Peak achieved | 426.6 / 433.7 | 1,451.1 / 1,489.5 | +1,024.5 / +1,062.9 (+240.16% / +249.16%, 3.40x / 3.49x) | +1,017.4 / +1,055.8 (+234.59% / +243.44%, 3.35x / 3.43x) |
| book | Max held | 50 / none | 75 / 75 | +25 / +25 (+50.00%, 1.50x) | từ none lên 75 / 75 it/s (150.0 RPS) |
| book | First broke | 75 / 50 | 100 / 100 | +25 / +25 (+33.33%, 1.33x) | +50 / +50 (+100.00%, 2.00x) |
| book | Peak achieved | 98.7 / 50.0 | 99.1 / 99.4 | +0.4 / +0.7 (+0.39% / +0.71%, 1.00x / 1.01x) | +49.1 / +49.4 (+98.17% / +98.80%, 1.98x / 1.99x) |
| contention | Max held | 200 / 400 | 800 / 600 | +600 / +400 (+300.00% / +200.00%, 4.00x / 3.00x) | +400 / +200 (+100.00% / +50.00%, 2.00x / 1.50x) |
| contention | First broke | 300 / 600 | 1,200 / 800 | +900 / +500 (+300.00% / +166.67%, 4.00x / 2.67x) | +600 / +200 (+100.00% / +33.33%, 2.00x / 1.33x) |
| contention | Peak achieved | 345.8 / 426.2 | 1,232.7 / 800.0 | +886.9 / +454.2 (+256.48% / +131.35%, 3.56x / 2.31x) | +806.5 / +373.8 (+189.23% / +87.71%, 2.89x / 1.88x) |
| race | Max held | 200 / 300 | 600 / 600 | +400 / +400 (+200.00%, 3.00x) | +300 / +300 (+100.00%, 2.00x) |
| race | First broke | 300 / 400 | 800 / 800 | +500 / +500 (+166.67%, 2.67x) | +400 / +400 (+100.00%, 2.00x) |
| race | Peak achieved | 324.4 / 397.2 | 799.4 / 800.0 | +475.0 / +475.6 (+146.43% / +146.61%, 2.46x / 2.47x) | +402.2 / +402.8 (+101.26% / +101.41%, 2.01x) |

### Độ trễ p50, p95, p99 và dropped iteration tại 10 mốc tải quyết định

Tại mười mốc tốc độ nơi Phase 1 chạm ngưỡng hoặc sụp hàng đợi, Phase 2 hạ p95 và p99 hàng chục đến hơn một nghìn lần ở cả hai lần chạy.

| Scenario và tốc độ | Chỉ số | Phase 1 (R1 / R2) | Phase 2 (R1 / R2) | Thay đổi so với P1 Run 1 | Thay đổi so với P1 Run 2 |
|---|---|---:|---:|---|---|
| account tại 1,200 it/s | p50 ms | 1.46 / 1.17 | 0.60 / 0.67 | -0.86 / -0.79 ms (-58.90% / -54.11%, 2.4x / 2.2x) | -0.57 / -0.50 ms (-48.72% / -42.74%, 1.9x / 1.7x) |
| account tại 1,200 it/s | p95 ms | 177.36 / 96.61 | 11.00 / 8.68 | -166.36 / -168.68 ms (-93.80% / -95.11%, 16.1x / 20.4x) | -85.61 / -87.93 ms (-88.61% / -91.02%, 8.8x / 11.1x) |
| account tại 1,200 it/s | p99 ms | 300.44 / 226.91 | 160.16 / 85.67 | -140.28 / -214.77 ms (-46.69% / -71.49%, 1.9x / 3.5x) | -66.75 / -141.24 ms (-29.42% / -62.24%, 1.4x / 2.6x) |
| account tại 1,200 it/s | dropped | 0 / 0 | 0 / 0 | 0 | 0 |
| account tại 1,600 it/s | p50 ms | 1.65 / 1.53 | 0.63 / 0.81 | -1.02 / -0.84 ms (-61.82% / -50.91%, 2.6x / 2.0x) | -0.90 / -0.72 ms (-58.82% / -47.06%, 2.4x / 1.9x) |
| account tại 1,600 it/s | p95 ms | 734.29 / 706.20 | 368.25 / 516.35 | -366.04 / -217.94 ms (-49.85% / -29.68%, 2.0x / 1.4x) | -337.95 / -189.85 ms (-47.85% / -26.88%, 1.9x / 1.4x) |
| account tại 1,600 it/s | p99 ms | 960.64 / 943.82 | 619.60 / 871.22 | -341.04 / -89.42 ms (-35.50% / -9.31%, 1.6x / 1.1x) | -324.22 / -72.60 ms (-34.35% / -7.69%, 1.5x / 1.1x) |
| account tại 1,600 it/s | dropped | 411 / 226 | 207 / 596 | -204 (-49.64%) / +185 (+45.01%) | -19 (-8.41%) / +370 (+163.72%) |
| browse tại 400 it/s | p50 ms | 48.88 / 38.50 | 0.83 / 0.83 | -48.05 / -48.05 ms (-98.30%, 58.9x) | -37.67 / -37.67 ms (-97.84%, 46.4x) |
| browse tại 400 it/s | p95 ms | 131.54 / 128.44 | 2.26 / 2.14 | -129.28 / -129.40 ms (-98.28% / -98.37%, 58.2x / 61.5x) | -126.18 / -126.30 ms (-98.24% / -98.33%, 56.8x / 60.0x) |
| browse tại 400 it/s | p99 ms | 179.77 / 186.93 | 5.20 / 6.99 | -174.57 / -172.78 ms (-97.11% / -96.11%, 34.6x / 25.7x) | -181.73 / -179.94 ms (-97.22% / -96.26%, 35.9x / 26.7x) |
| browse tại 400 it/s | dropped | 0 / 0 | 0 / 0 | 0 | 0 |
| browse tại 800 it/s | p50 ms | 1,273.35 / 1,167.05 | 0.89 / 0.85 | -1,272.46 / -1,272.50 ms (-99.93%, 1,430.7x / 1,498.1x) | -1,166.16 / -1,166.20 ms (-99.92% / -99.93%, 1,311.3x / 1,373.0x) |
| browse tại 800 it/s | p95 ms | 2,060.38 / 1,920.25 | 22.17 / 8.85 | -2,038.21 / -2,051.53 ms (-98.92% / -99.57%, 92.9x / 232.8x) | -1,898.08 / -1,911.40 ms (-98.85% / -99.54%, 86.6x / 217.0x) |
| browse tại 800 it/s | p99 ms | 2,215.26 / 2,098.56 | 76.06 / 47.09 | -2,139.20 / -2,168.17 ms (-96.57% / -97.87%, 29.1x / 47.0x) | -2,022.50 / -2,051.47 ms (-96.38% / -97.76%, 27.6x / 44.6x) |
| browse tại 800 it/s | dropped | 22,350 / 21,823 | 0 / 0 | -22,350 (-100.00%) | -21,823 (-100.00%) |
| book tại 50 it/s | p50 ms | 7.50 / 5.76 | 5.01 / 5.00 | -2.49 / -2.50 ms (-33.20% / -33.33%, 1.5x) | -0.75 / -0.76 ms (-13.02% / -13.19%, 1.1x / 1.2x) |
| book tại 50 it/s | p95 ms | 9.89 / 8.28 | 6.69 / 6.35 | -3.20 / -3.54 ms (-32.36% / -35.79%, 1.5x / 1.6x) | -1.59 / -1.93 ms (-19.20% / -23.31%, 1.2x / 1.3x) |
| book tại 50 it/s | p99 ms | 19.50 / 83.75 | 13.46 / 12.95 | -6.04 / -6.55 ms (-30.97% / -33.59%, 1.4x / 1.5x) | -70.29 / -70.80 ms (-83.93% / -84.54%, 6.2x / 6.5x) |
| book tại 50 it/s | dropped | 0 / 3 | 0 / 0 | 0 | -3 (-100.00%) |
| book tại 75 it/s | p50 ms | 6.92 / không đo | 4.81 / 4.92 | -2.11 / -2.00 ms (-30.49% / -28.90%, 1.4x) | không đo ở R2 |
| book tại 75 it/s | p95 ms | 9.29 / không đo | 6.95 / 7.07 | -2.34 / -2.22 ms (-25.19% / -23.90%, 1.3x) | không đo ở R2 |
| book tại 75 it/s | p99 ms | 73.71 / không đo | 25.50 / 19.00 | -48.21 / -54.71 ms (-65.40% / -74.22%, 2.9x / 3.9x) | không đo ở R2 |
| book tại 75 it/s | dropped | 1 / không đo | 0 / 0 | -1 (-100.00%) | không đo ở R2 |
| book tại 100 it/s | p50 ms | 6.83 / không đo | 4.80 / 4.65 | -2.03 / -2.18 ms (-29.72% / -31.92%, 1.4x / 1.5x) | không đo ở R2 |
| book tại 100 it/s | p95 ms | 9.83 / không đo | 7.34 / 6.40 | -2.49 / -3.43 ms (-25.33% / -34.89%, 1.3x / 1.5x) | không đo ở R2 |
| book tại 100 it/s | p99 ms | 146.84 / không đo | 152.65 / 82.83 | +5.81 (+3.96%) / -64.01 ms (-43.59%, 1.8x) | không đo ở R2 |
| book tại 100 it/s | dropped | 80 / không đo | 56 / 36 | -24 / -44 (-30.00% / -55.00%) | không đo ở R2 |
| contention tại 400 it/s | p50 ms | 3,065.84 / 13.65 | 2.81 / 3.65 | -3,063.03 / -3,062.19 ms (-99.91% / -99.88%, 1,091.0x / 840.0x) | -10.84 / -10.00 ms (-79.41% / -73.26%, 4.9x / 3.7x) |
| contention tại 400 it/s | p95 ms | 6,353.35 / 83.67 | 5.18 / 7.95 | -6,348.17 / -6,345.40 ms (-99.92% / -99.87%, 1,226.5x / 799.2x) | -78.49 / -75.72 ms (-93.81% / -90.50%, 16.2x / 10.5x) |
| contention tại 400 it/s | p99 ms | 6,888.33 / 167.65 | 13.68 / 29.56 | -6,874.65 / -6,858.77 ms (-99.80% / -99.57%, 503.5x / 233.0x) | -153.97 / -138.09 ms (-91.84% / -82.37%, 12.3x / 5.7x) |
| contention tại 400 it/s | dropped | 3,251 / 0 | 0 / 0 | -3,251 (-100.00%) | 0 |
| contention tại 800 it/s | p50 ms | không đo / 4,854.08 | 3.06 / 5.13 | không đo ở R1 | -4,851.02 / -4,848.95 ms (-99.94% / -99.89%, 1,586.3x / 946.2x) |
| contention tại 800 it/s | p95 ms | không đo / 5,620.68 | 100.95 / 392.26 | không đo ở R1 | -5,519.73 / -5,228.42 ms (-98.20% / -93.02%, 55.7x / 14.3x) |
| contention tại 800 it/s | p99 ms | không đo / 5,961.10 | 200.02 / 710.36 | không đo ở R1 | -5,761.08 / -5,250.74 ms (-96.64% / -88.08%, 29.8x / 8.4x) |
| contention tại 800 it/s | dropped | không đo / 22,426 | 0 / 0 | không đo ở R1 | -22,426 (-100.00%) |
| race tại 400 it/s | p50 ms | 4,225.76 / 739.05 | 5.58 / 5.76 | -4,220.18 / -4,220.00 ms (-99.87% / -99.86%, 757.3x / 733.6x) | -733.47 / -733.29 ms (-99.24% / -99.22%, 132.4x / 128.3x) |
| race tại 400 it/s | p95 ms | 8,009.27 / 1,522.60 | 11.95 / 13.12 | -7,997.32 / -7,996.15 ms (-99.85% / -99.84%, 670.2x / 610.5x) | -1,510.65 / -1,509.48 ms (-99.22% / -99.14%, 127.4x / 116.1x) |
| race tại 400 it/s | p99 ms | 8,770.90 / 1,857.84 | 19.51 / 25.52 | -8,751.39 / -8,745.38 ms (-99.78% / -99.71%, 449.6x / 343.7x) | -1,838.33 / -1,832.32 ms (-98.95% / -98.63%, 95.2x / 72.8x) |
| race tại 400 it/s | dropped | 4,540 / 167 | 0 / 0 | -4,540 (-100.00%) | -167 (-100.00%) |

### Toàn bộ 25 điểm tốc độ chung (p95)

<details>
<summary>Bảng p95 trên toàn bộ 25 điểm tốc độ chung giữa Phase 1 và Phase 2 (kèm chênh lệch ms và %)</summary>

Chênh lệch tuyệt đối là `Phase 2 - Phase 1` (ms), phần trăm chênh lệch là `(Phase 2 - Phase 1) / Phase 1 * 100` tính trên số hai chữ số thập phân (ghi `P2 R1 / P2 R2`). Dấu `-` đứng một mình nghĩa là lần chạy đó không đo tốc độ tương ứng.

| Scenario | Mục tiêu | Phase 1 (R1 / R2) ms | Phase 2 (R1 / R2) ms | So với Phase 1 Run 1 (P2 R1 / P2 R2) | So với Phase 1 Run 2 (P2 R1 / P2 R2) |
|---|---:|---:|---:|---:|---:|
| account | 50 | 3.18 / 2.77 | 1.75 / 1.73 | -1.43 / -1.45 ms (-44.97% / -45.60%) | -1.02 / -1.04 ms (-36.82% / -37.55%) |
| account | 100 | 2.40 / 1.97 | 1.52 / 1.50 | -0.88 / -0.90 ms (-36.67% / -37.50%) | -0.45 / -0.47 ms (-22.84% / -23.86%) |
| account | 200 | 2.03 / 1.68 | 1.33 / 1.26 | -0.70 / -0.77 ms (-34.48% / -37.93%) | -0.35 / -0.42 ms (-20.83% / -25.00%) |
| account | 400 | 2.23 / 1.95 | 1.27 / 1.27 | -0.96 / -0.96 ms (-43.05% / -43.05%) | -0.68 / -0.68 ms (-34.87% / -34.87%) |
| account | 800 | 3.56 / 3.70 | 2.50 / 2.57 | -1.06 / -0.99 ms (-29.78% / -27.81%) | -1.20 / -1.13 ms (-32.43% / -30.54%) |
| account | 1,200 | 177.36 / 96.61 | 11.00 / 8.68 | -166.36 / -168.68 ms (-93.80% / -95.11%) | -85.61 / -87.93 ms (-88.61% / -91.02%) |
| account | 1,600 | 734.29 / 706.20 | 368.25 / 516.35 | -366.04 / -217.94 ms (-49.85% / -29.68%) | -337.95 / -189.85 ms (-47.85% / -26.88%) |
| browse | 50 | 4.22 / 3.85 | 1.70 / 1.68 | -2.52 / -2.54 ms (-59.72% / -60.19%) | -2.15 / -2.17 ms (-55.84% / -56.36%) |
| browse | 100 | 4.93 / 4.62 | 1.66 / 1.47 | -3.27 / -3.46 ms (-66.33% / -70.18%) | -2.96 / -3.15 ms (-64.07% / -68.18%) |
| browse | 200 | 9.95 / 8.69 | 1.47 / 1.45 | -8.48 / -8.50 ms (-85.23% / -85.43%) | -7.22 / -7.24 ms (-83.08% / -83.31%) |
| browse | 400 | 131.54 / 128.44 | 2.26 / 2.14 | -129.28 / -129.40 ms (-98.28% / -98.37%) | -126.18 / -126.30 ms (-98.24% / -98.33%) |
| browse | 800 | 2,060.38 / 1,920.25 | 22.17 / 8.85 | -2,038.21 / -2,051.53 ms (-98.92% / -99.57%) | -1,898.08 / -1,911.40 ms (-98.85% / -99.54%) |
| book | 50 | 9.89 / 8.28 | 6.69 / 6.35 | -3.20 / -3.54 ms (-32.36% / -35.79%) | -1.59 / -1.93 ms (-19.20% / -23.31%) |
| book | 75 | 9.29 / - | 6.95 / 7.07 | -2.34 / -2.22 ms (-25.19% / -23.90%) | - |
| book | 100 | 9.83 / - | 7.34 / 6.40 | -2.49 / -3.43 ms (-25.33% / -34.89%) | - |
| contention | 50 | 13.02 / 8.19 | 4.40 / 4.40 | -8.62 / -8.62 ms (-66.21% / -66.21%) | -3.79 / -3.79 ms (-46.28% / -46.28%) |
| contention | 100 | 10.24 / 7.61 | 4.21 / 4.77 | -6.03 / -5.47 ms (-58.89% / -53.42%) | -3.40 / -2.84 ms (-44.68% / -37.32%) |
| contention | 200 | 16.63 / 9.14 | 4.27 / 5.84 | -12.36 / -10.79 ms (-74.32% / -64.88%) | -4.87 / -3.30 ms (-53.28% / -36.11%) |
| contention | 400 | 6,353.35 / 83.67 | 5.18 / 7.95 | -6,348.17 / -6,345.40 ms (-99.92% / -99.87%) | -78.49 / -75.72 ms (-93.81% / -90.50%) |
| contention | 600 | - / 5,620.81 | - / 20.68 | - | - / -5,600.13 ms (- / -99.63%) |
| contention | 800 | - / 5,620.68 | 100.95 / 392.26 | - | -5,519.73 / -5,228.42 ms (-98.20% / -93.02%) |
| race | 50 | 9.91 / 7.96 | 6.98 / 7.27 | -2.93 / -2.64 ms (-29.57% / -26.64%) | -0.98 / -0.69 ms (-12.31% / -8.67%) |
| race | 100 | 10.10 / 7.77 | 8.17 / 6.65 | -1.93 / -3.45 ms (-19.11% / -34.16%) | +0.40 / -1.12 ms (+5.15% / -14.41%) |
| race | 200 | 15.52 / 10.90 | 8.85 / 8.70 | -6.67 / -6.82 ms (-42.98% / -43.94%) | -2.05 / -2.20 ms (-18.81% / -20.18%) |
| race | 400 | 8,009.27 / 1,522.60 | 11.95 / 13.12 | -7,997.32 / -7,996.15 ms (-99.85% / -99.84%) | -1,510.65 / -1,509.48 ms (-99.22% / -99.14%) |

</details>

### Goodput đặt vé (201) và năng lực xử lý xung đột (409)

Dưới đây là số liệu đối chiếu từ bảng SQL verification trên toàn bộ các mức tải chung của `contention` và `race`.

| Scenario và tốc độ | Chỉ tiêu | Phase 1 (R1 / R2) | Phase 2 (R1 / R2) | So với Phase 1 Run 1 | So với Phase 1 Run 2 |
|---|---|---:|---:|---|---|
| contention tại 400 it/s | Tổng `409` xử lý | 20,740 / 23,991 | 23,991 / 23,991 | +3,251 / +3,251 (+15.68% / +15.68%, 1.16x) | 0 (0.00%, 1.00x) |
| contention tại 800 it/s | Tổng `409` xử lý | không đo / 25,565 | 47,991 / 47,992 | không đo ở R1 | +22,426 / +22,427 (+87.72% / +87.73%, 1.88x) |
| race tại 50 it/s | Đơn `201` (abandoned) | 2,996 / 2,999 | 2,995 / 2,995 | -1 (-0.03%, 1.00x) | -4 (-0.13%, 1.00x) |
| race tại 100 it/s | Đơn `201` (abandoned) | 5,946 / 5,979 | 5,871 / 5,928 | -75 / -18 (-1.26% / -0.30%, 0.99x / 1.00x) | -108 / -51 (-1.81% / -0.85%, 0.98x / 0.99x) |
| race tại 200 it/s | Đơn `201` (abandoned) | 6,189 / 8,763 | 7,132 / 7,146 | +943 / +957 (+15.24% / +15.46%, 1.15x) | -1,631 / -1,617 (-18.61% / -18.45%, 0.81x / 0.82x) |
| race tại 400 it/s | Đơn `201` (abandoned) | 206 / 873 | 7,120 / 6,849 | +6,914 / +6,643 (+3,356.31% / +3,224.76%, 34.56x / 33.25x) | +6,247 / +5,976 (+715.58% / +684.54%, 8.16x / 7.85x) |

Ở `race` 200 it/s, Phase 2 hoàn tất 7,132 và 7,146 đơn `201` (+15.24% và +15.46% so với Phase 1 Run 1 là 6,189, thấp hơn -18.61% và -18.45% so với Phase 1 Run 2 là 8,763 vì độ trễ commit 2.877 và 2.888 ms trên đĩa ảo làm giao dịch giữ ghế lâu hơn trên tập 10 ghế). Khi lên 400 it/s, nơi Phase 1 sụp hàng đợi xuống còn 206 và 873 đơn, Phase 2 hoàn tất 7,120 và 6,849 đơn `201` (gấp 34.56x / 33.25x Phase 1 Run 1 và 8.16x / 7.85x Phase 1 Run 2). Tại 600 it/s (ngưỡng mới giữ được ở cả hai phiên), Phase 2 hoàn tất 6,078 và 6,351 đơn `201` bên cạnh 29,923 và 29,650 phản hồi `409` (`83.12%` và `82.36%` lượt thử gặp xung đột).

### Tài nguyên hệ thống (CPU, Hikari, Tomcat, GC)

Trong hai bảng dưới đây, ký hiệu `đ%` biểu thị chênh lệch tuyệt đối theo điểm phần trăm, còn ký hiệu `%` trong ngoặc là tỷ lệ thay đổi tương đối `(Phase 2 - Phase 1) / Phase 1 * 100`.

#### Bảng A. Đối chiếu ở đúng cùng mức tải mục tiêu

| Scenario và tốc độ | Chỉ số tài nguyên | Phase 1 | Phase 2 (R1 / R2) | Chênh lệch tuyệt đối và % |
|---|---|---:|---:|---|
| account tại 1,600 it/s (vs P1 Run 1) | Java CPU % | 129.97 | 71.23 / 76.79 | -58.74 / -53.18 đ% (-45.20% / -40.92%) |
| account tại 1,600 it/s (vs P1 Run 1) | PostgreSQL CPU % | 41.35 | 1.03 / 1.42 | -40.32 / -39.93 đ% (-97.50% / -96.56%) |
| account tại 1,600 it/s (vs P1 Run 1) | Hikari pending đỉnh / acquire ms | 74 / 1.03 | 0 / 0.04 và 0 / 0.01 | -74 (-100.00%) / -0.99 đến -1.02 ms (-96.47% đến -98.86%) |
| account tại 1,600 it/s (vs P1 Run 1) | Tomcat đỉnh / GC pause ms | 70 / 393 | 7 / 61 và 4 / 47 | -63 / -66 (-90.00% / -94.29%) / -332 / -346 ms (-84.48% / -88.04%) |
| account tại 1,600 it/s (vs P1 Run 2) | Java CPU % | 135.06 | 71.23 / 76.79 | -63.83 / -58.27 đ% (-47.26% / -43.15%) |
| account tại 1,600 it/s (vs P1 Run 2) | PostgreSQL CPU % | 36.83 | 1.03 / 1.42 | -35.80 / -35.41 đ% (-97.20% / -96.13%) |
| account tại 1,600 it/s (vs P1 Run 2) | Hikari pending đỉnh / acquire ms | 187 / 3.52 | 0 / 0.04 và 0 / 0.01 | -187 (-100.00%) / -3.48 đến -3.51 ms (-98.97% đến -99.67%) |
| account tại 1,600 it/s (vs P1 Run 2) | Tomcat đỉnh / GC pause ms | 200 / 380 | 7 / 61 và 4 / 47 | -193 / -196 (-96.50% / -98.00%) / -319 / -333 ms (-83.95% / -87.63%) |
| book tại 50 it/s (vs P1 Run 2) | Java CPU % / PostgreSQL CPU % | 34.16 / 13.15 | 17.36 / 10.75 và 16.45 / 10.54 | Java -16.80 / -17.71 đ% (-49.18% / -51.83%); PG -2.40 / -2.61 đ% (-18.23% / -19.88%) |
| book tại 50 it/s (vs P1 Run 2) | iowait % / Acquire ms / GC pause ms | 6.20 / 0.16 / 29 | 9.60 / 0.01 / 0 và 9.64 / 0.02 / 0 | iowait +3.40 / +3.44 đ%; acquire -0.15 / -0.14 ms (-91.00% / -89.97%); GC -29 ms (-100.00%) |
| book tại 75 it/s (vs P1 Run 1) | Java CPU % / PostgreSQL CPU % | 39.26 / 23.28 | 21.67 / 14.75 và 22.45 / 13.88 | Java -17.59 / -16.81 đ% (-44.80% / -42.81%); PG -8.53 / -9.40 đ% (-36.65% / -40.39%) |
| book tại 75 it/s (vs P1 Run 1) | iowait % / Acquire ms / GC pause ms | 12.43 / 0.21 / 31 | 14.10 / 0.01 / 7 và 14.38 / 0.01 / 7 | iowait +1.67 / +1.95 đ%; acquire -0.20 ms (-97.54% / -97.37%); GC -24 ms (-77.42%) |
| race tại 400 it/s (vs P1 Run 2) | Java CPU % / PostgreSQL CPU % | 141.92 / 148.58 | 68.17 / 61.28 và 68.57 / 59.42 | Java -73.75 / -73.35 đ% (-51.96% / -51.68%); PG -87.30 / -89.16 đ% (-58.76% / -60.01%) |
| race tại 400 it/s (vs P1 Run 2) | Hikari pending đỉnh / acquire ms | 192 / 88.28 | 0 / 0.00 | -192 (-100.00%) / -88.28 ms (-100.00%) |
| race tại 400 it/s (vs P1 Run 2) | Tomcat đỉnh / GC pause ms | 200 / 326 | 7 / 18 và 7 / 25 | -193 (-96.50%) / -308 / -301 ms (-94.48% / -92.33%) |
| race tại 400 it/s (vs P1 Run 2) | Rollback / iowait % | 22,876 / 0.61 | 16,817 / 18.32 và 17,088 / 18.59 | Giảm 6,059 / 5,788 rollback (-26.49% / -25.30%); iowait +17.71 / +17.98 đ% do 7,120 / 6,849 đơn `201` ghi WAL thực |

#### Bảng B. Phase 2 chịu tải cao hơn vẫn tiêu thụ ít tài nguyên hơn

Vì Phase 1 hỏng ở `browse 600` và `contention 300 / 600` trong khi Phase 2 giữ ổn định đến `browse 800` và `contention 800 / 600`, bảng dưới so sánh step tải cao của Phase 2 với step hỏng của Phase 1.

| Mốc đối chiếu | Chỉ số tài nguyên | Phase 1 | Phase 2 (R1 / R2) | Chênh lệch của Phase 2 dù tải cao hơn |
|---|---|---:|---:|---|
| browse Phase 2 tại 800 it/s vs Phase 1 Run 1 / Run 2 tại 600 it/s | Tốc độ thực đạt (it/s) | 419.5 / 430.3 | 800.0 / 800.0 | +380.5 (+90.71%) so với R1; +369.7 (+85.92%) so với R2 |
| browse Phase 2 tại 800 it/s vs Phase 1 Run 1 / Run 2 tại 600 it/s | Java CPU % / PostgreSQL CPU % | 136.83 / 64.12 (R1); 135.07 / 63.41 (R2) | 87.79 / 17.04 và 83.17 / 16.51 | Java -49.04 / -53.66 đ% (vs R1) và -47.28 / -51.90 đ% (vs R2); PG giảm 73.13% đến 74.25% |
| browse Phase 2 tại 800 it/s vs Phase 1 Run 1 / Run 2 tại 600 it/s | k6 CPU % / Hikari pending / Tomcat đỉnh / GC ms | 92.37 / 31 / 43 / 345 (R1); 92.82 / 36 / 46 / 296 (R2) | 59.14 / 0 / 3 / 61 và 56.41 / 0 / 3 / 50 | k6 giảm 35.98% đến 39.23%; pending -100.00%; Tomcat -93.02% / -93.48%; GC giảm 79.39% đến 85.51% |
| contention Phase 2 tại 400 it/s vs Phase 1 Run 1 tại 300 it/s | Tốc độ thực đạt (it/s) | 300.0 | 400.0 / 400.0 | +100.0 (+33.34%) |
| contention Phase 2 tại 400 it/s vs Phase 1 Run 1 tại 300 it/s | Java CPU % / PostgreSQL CPU % | 105.63 / 142.53 | 59.43 / 46.28 và 73.93 / 53.66 | Java -46.20 / -31.70 đ% (-43.74% / -30.01%); PG -96.25 / -88.87 đ% (-67.53% / -62.35%) |
| contention Phase 2 tại 400 it/s vs Phase 1 Run 1 tại 300 it/s | Hikari pending / Tomcat đỉnh / GC ms | 189 / 200 / 174 | 0 / 4 / 34 và 0 / 5 / 39 | Pending -100.00%; Tomcat -196 / -195 (-98.00% / -97.50%); GC -140 / -135 ms (-80.46% / -77.59%) |
| contention Phase 2 tại 800 it/s vs Phase 1 Run 2 tại 600 it/s | Tốc độ thực đạt (it/s) | 425.4 | 800.0 / 800.0 | +374.6 (+88.06% / +88.07%) |
| contention Phase 2 tại 800 it/s vs Phase 1 Run 2 tại 600 it/s | Java CPU % / PostgreSQL CPU % | 140.87 / 126.72 | 99.44 / 93.11 và 112.13 / 103.89 | Java -41.43 / -28.74 đ% (-29.41% / -20.40%); PG -33.61 / -22.83 đ% (-26.52% / -18.01%) |
| contention Phase 2 tại 800 it/s vs Phase 1 Run 2 tại 600 it/s | Hikari pending / acquire ms / Tomcat đỉnh / GC ms | 189 / 97.07 / 200 / 414 | 0 / 0.00 / 7 / 74 và 0 / 0.00 / 30 / 97 | Pending và acquire -100.00%; Tomcat -96.50% / -85.00%; GC -82.13% / -76.57% |

### Chi phí truy vấn SQL trên đường nóng và chuyển dịch điểm nghẽn

| Scenario | Chi phí SQL chính ở Phase 1 (`4d40ac3`) | Chi phí SQL tương ứng ở Phase 2 (`6028d40`) | Thay đổi đo được và điểm nghẽn mới ở Phase 2 |
|---|---|---|---|
| account | Tại 1,600 it/s có 95,591 / 95,774 lần đọc `account` (2,123 / 1,847 ms) và 95,591 / 95,774 lần `BEGIN READ ONLY` (723 / 617 ms); 70 / 200 Tomcat thread và 74 / 187 Hikari pending | Tại 1,600 it/s còn 3,610 / 3,841 lần đọc `account` (88 / 121 ms); 0 lần `BEGIN READ ONLY`; Java CPU hạ còn 71.23% / 76.79% và Tomcat đỉnh chỉ 7 / 4 trên 40 | Giảm 95.98% đến 96.23% số lần đọc `account`, giảm 93.45% đến 95.85% thời gian DB, xóa 100% `BEGIN READ ONLY`; điểm nghẽn dịch sang đợt mở 1,607 / 1,618 kết nối TCP từ k6 (`con_max` 1,079.02 / 1,083.04 ms) |
| browse | Tại 600 it/s có 25,168 / 25,818 lần đọc `seat` (9,674 / 9,372 ms) và đọc `showtime` tốn 5,870 / 5,756 ms cộng 642 / 587 ms; k6 bão hòa 92.37% / 92.82% CPU | Từ 50 đến 1,600 it/s, truy vấn `seat` và `showtime` đều 0 ms; tại 800 it/s chỉ còn đọc `booked_seat` 48,002 lần (471 / 524 ms, 0.010 / 0.011 ms/lần) | Xóa 100% truy vấn `seat` và `showtime` nhờ tầng cache catalog, suất chiếu và sơ đồ ghế; nâng `max held` lên 800 / 800 it/s (1,600.0 RPS); ở 1,200 it/s p95 tăng lên 327.62 / 313.85 ms |
| book | Tại step hỏng (75 / 50 it/s), đọc `seat` 4,512 / 3,010 lần tốn 888 / 550 ms, kèm các lệnh `insert into booking` và `update booking` tách rời | Đọc `seat` bằng 0 ms; lệnh `delete` dư thừa trên đường nóng bằng 0; 1-CTE giữ ghế và CTE thanh toán tốn 0.307 đến 0.317 ms ở 100 it/s | Xóa 100% truy vấn đọc bảng `seat`, xóa `409` đầu step (check 100.00% qua `book_slot_span`), nâng `max held` lên 75 / 75 it/s; tại 100 it/s chạm trần I/O `wal_sync` trên đĩa ~2.9 đến 3.0 ms/commit |
| contention | Tại step hỏng (300 / 600 it/s), `findOccupiedSeats` tốn 95,431 ms (6.646 ms/lần) và 68,335 ms (2.825 ms/lần), đọc `seat` 5,888 / 11,598 ms | Tại 800 it/s, `findOccupiedSeats` còn 1,439 / 2,004 ms (0.032 / 0.045 ms/lần); `select ... for share` và `delete` biến mất khỏi top SQL | Thời gian trung bình `findOccupiedSeats` giảm 99.32% đến 99.52% so với R1 và 98.41% đến 98.87% so với R2; điểm nghẽn dịch lên vùng 800 đến 1,200 it/s |
| race | Tại step hỏng (300 / 400 it/s), `findOccupiedSeats` tốn 149,275 ms (9.238 ms/lần) và 51,148 ms (2.228 ms/lần), đọc `seat` 7,858 / 10,630 ms | Tại 400 it/s, `findOccupiedSeats` còn 550 / 547 ms (0.033 / 0.032 ms/lần); tại 800 it/s, `with doomed as ... delete` chỉ chạy 2,125 / 1,486 lần (218 / 97 ms) | Thời gian DB `findOccupiedSeats` tại 400 it/s giảm 98.92% / 98.93% (nhanh hơn 67.5x / 69.6x mỗi lần gọi) so với P1 R2; nâng `max held` lên 600 / 600 it/s; tại 800 it/s chờ Lock giữ dòng `showtime` |

## So sánh giữa hai lần chạy Phase 2 (`Run 1` và `Run 2`)

| Scenario | Run 1 cao nhất giữ được | Run 2 cao nhất giữ được | Chênh lệch | Diễn biến giữa hai lần chạy |
|---|---:|---:|---:|---|
| account | 1,200 | 1,200 | 0% | Cùng giữ chắc 1,200 it/s (`p95 = 11.00 / 8.68 ms`) và cùng nghẽn ở 1,600 it/s |
| browse | 800 | 800 | 0% | Cùng giữ 800 it/s (`22.17 / 8.85 ms`) và vượt p95 tại 1,200 it/s (`327.62 / 313.85 ms`) |
| book | 75 | 75 | 0% | Cùng giữ 75 it/s (`6.95 / 7.07 ms`) và cùng rơi iteration tại 100 it/s (`56 / 36` dropped) |
| contention | 800 | 600 | -25% | Run 1 giữ 800 it/s (`100.95 ms`); Run 2 giữ 600 it/s (`20.68 ms`) và vượt p95 lên 392.26 ms ở 800 it/s (chạy thêm step giữa 600) |
| race | 600 | 600 | 0% | Cùng giữ 600 it/s (`26.76 / 21.05 ms`) và cùng vượt nhẹ 200 ms tại 800 it/s (`220.94 / 204.19 ms`) |

Cả hai phiên Phase 2 đều chạy trên cùng phần cứng `Intel Xeon @ 2.20 GHz` (L3 55 MiB) với tốc độ ghi WAL gần tương đương (`2.856` đến `3.018 ms` mỗi commit trên `book`), nên độ lặp lại ổn định hơn hẳn khi khác dòng CPU. Trong 28 step tốc độ chung giữa Run 1 và Run 2, 17 trên 28 step có chênh lệch p95 dưới 10% (trong đó toàn bộ tải thấp đến trung bình của `account` 50 đến 800 it/s chỉ chênh 0.00% đến 5.26%, `book` 50 đến 75 it/s chênh 1.73% đến 5.08%), và 11 trên 28 step chênh trên 10% chủ yếu tại các ngưỡng sát vùng chuyển trạng thái hoặc bão hòa như `browse` 800, `account` 1,200 đến 1,600 và `contention` 200 đến 800.

<details>
<summary>p95 trên toàn bộ 28 step chung giữa Phase 2 Run 1 và Run 2</summary>

Chênh lệch là `abs(Run 2 - Run 1) / Run 1 * 100`, tính trên giá trị p95 hai chữ số thập phân của mỗi lần chạy.

| Scenario | Mục tiêu chung | Run 1 p95 ms | Run 2 p95 ms | Chênh lệch | Trên 10% |
|---|---:|---:|---:|---:|---|
| account | 50 | 1.75 | 1.73 | 1.14% | không |
| account | 100 | 1.52 | 1.50 | 1.32% | không |
| account | 200 | 1.33 | 1.26 | 5.26% | không |
| account | 400 | 1.27 | 1.27 | 0.00% | không |
| account | 800 | 2.50 | 2.57 | 2.80% | không |
| account | 1,200 | 11.00 | 8.68 | 21.09% | có |
| account | 1,600 | 368.25 | 516.35 | 40.22% | có |
| browse | 50 | 1.70 | 1.68 | 1.18% | không |
| browse | 100 | 1.66 | 1.47 | 11.45% | có |
| browse | 200 | 1.47 | 1.45 | 1.36% | không |
| browse | 400 | 2.26 | 2.14 | 5.31% | không |
| browse | 800 | 22.17 | 8.85 | 60.08% | có |
| browse | 1,200 | 327.62 | 313.85 | 4.20% | không |
| browse | 1,600 | 835.07 | 768.40 | 7.98% | không |
| book | 50 | 6.69 | 6.35 | 5.08% | không |
| book | 75 | 6.95 | 7.07 | 1.73% | không |
| book | 100 | 7.34 | 6.40 | 12.81% | có |
| contention | 50 | 4.40 | 4.40 | 0.00% | không |
| contention | 100 | 4.21 | 4.77 | 13.30% | có |
| contention | 200 | 4.27 | 5.84 | 36.77% | có |
| contention | 400 | 5.18 | 7.95 | 53.47% | có |
| contention | 800 | 100.95 | 392.26 | 288.57% | có |
| race | 50 | 6.98 | 7.27 | 4.15% | không |
| race | 100 | 8.17 | 6.65 | 18.60% | có |
| race | 200 | 8.85 | 8.70 | 1.69% | không |
| race | 400 | 11.95 | 13.12 | 9.79% | không |
| race | 600 | 26.76 | 21.05 | 21.34% | có |
| race | 800 | 220.94 | 204.19 | 7.58% | không |

</details>

## Bằng chứng PostgreSQL và Observability (Issue #44)

### Thống kê `pg_stat_wal` và `cinema.booking.db.commit` theo từng step

Bảng dưới ghi hiệu số của ba scenario có thao tác ghi từ `phase2-evidence.txt` (`account` và `browse` có 0 commit booking và chỉ phát sinh 2 đến 4 lần `wal_sync` nền mỗi step). Dấu `-` ở một cột nghĩa là phiên tương ứng không chạy step đó.

| Scenario | Tốc độ it/s | Số commit (R1 / R2) | Trung bình commit ms (R1 / R2) | `wal_sync` (R1 / R2) | Tổng `wal_sync` ms (R1 / R2) | Dung lượng WAL MiB (R1 / R2) | Tỷ lệ `wal_sync` / commit (R1 / R2) |
|---|---:|---:|---:|---:|---:|---:|---:|
| book | 50 | 6,002 / 6,002 | 2.933 / 2.907 | 5,994 / 5,990 | 15,153.4 / 15,016.9 | 6.68 / 6.68 | 0.999 / 0.998 |
| book | 75 | 9,002 / 9,002 | 2.967 / 3.001 | 8,908 / 8,992 | 22,442.4 / 23,041.4 | 9.85 / 9.79 | 0.990 / 0.999 |
| book | 100 | 11,890 / 11,930 | 3.018 / 2.856 | 11,606 / 11,661 | 28,903.9 / 27,640.3 | 13.22 / 13.21 | 0.976 / 0.977 |
| contention | 50 | 10 / 10 | 2.840 / 3.056 | 1,103 / 1,108 | 2,984.8 / 2,978.0 | 3.91 / 4.07 | 110.300 / 110.800 |
| contention | 100 | 10 / 10 | 2.822 / 3.317 | 1,112 / 1,114 | 3,192.3 / 3,237.2 | 4.42 / 4.47 | 111.200 / 111.400 |
| contention | 200 | 10 / 10 | 2.998 / 3.685 | 1,148 / 1,149 | 3,208.7 / 4,006.1 | 9.57 / 9.62 | 114.800 / 114.900 |
| contention | 400 | 10 / 10 | 3.347 / 4.307 | 1,180 / 1,175 | 3,494.2 / 4,737.8 | 24.05 / 24.30 | 118.000 / 117.500 |
| contention | 600 | - / 10 | - / 5.381 | - / 1,176 | - / 4,566.4 | - / 30.42 | - / 117.600 |
| contention | 800 | 10 / 10 | 3.887 / 7.516 | 1,180 / 1,167 | 4,010.5 / 5,315.0 | 43.82 / 44.79 | 118.000 / 116.700 |
| contention | 1,200 | 10 / - | 18.854 / - | 1,249 / - | 5,341.9 / - | 61.30 / - | 124.900 / - |
| contention | 1,600 | 10 / - | 26.195 / - | 1,171 / - | 6,764.7 / - | 68.88 / - | 117.100 / - |
| race | 50 | 5,990 / 5,990 | 2.944 / 3.169 | 6,044 / 6,047 | 15,471.5 / 16,683.3 | 5.19 / 8.32 | 1.009 / 1.010 |
| race | 100 | 11,742 / 11,856 | 3.005 / 2.875 | 11,704 / 11,822 | 30,643.0 / 29,608.5 | 7.62 / 7.66 | 0.997 / 0.997 |
| race | 200 | 14,264 / 14,292 | 2.877 / 2.888 | 14,630 / 14,691 | 36,013.9 / 36,450.9 | 13.43 / 13.50 | 1.026 / 1.028 |
| race | 400 | 14,240 / 13,698 | 3.083 / 3.261 | 14,937 / 14,354 | 37,744.3 / 38,200.7 | 24.62 / 24.52 | 1.049 / 1.048 |
| race | 600 | 12,156 / 12,702 | 3.731 / 3.293 | 12,750 / 13,424 | 35,198.4 / 34,782.7 | 36.04 / 44.38 | 1.049 / 1.057 |
| race | 800 | 8,236 / 9,834 | 5.373 / 4.732 | 8,927 / 10,452 | 29,212.7 / 30,767.9 | 56.26 / 48.88 | 1.084 / 1.063 |

**Đánh giá thực nghiệm `commit_delay = 100` và `commit_siblings = 3` (P4).** Trên cả hai lần chạy Phase 2, độ trễ ghi WAL trên `book` duy trì quanh `2.856` đến `3.018 ms` mỗi commit. Tỷ lệ `wal_sync / commit` giảm nhẹ từ `0.999 / 0.998` (50 it/s) xuống `0.990 / 0.999` (75 it/s) và `0.976 / 0.977` (100 it/s), chỉ gom được tối đa `2.3%` đến `2.4%` lượt flush đĩa vì ở tốc độ 75 đến 100 it/s số phiên chờ commit đồng thời ít khi đạt ngưỡng 3 sibling. Thời gian `wal_sync_time` vẫn chiếm `86.1% / 86.1%` tổng thời gian commit ở 50 it/s, `84.0% / 85.3%` ở 75 it/s và `80.5% / 81.1%` ở 100 it/s. Ở `contention`, tỷ lệ `wal_sync / commit` vượt `110` lần vì hàng chục nghìn giao dịch rollback mỗi phút vẫn phải đồng bộ bản ghi WAL hủy giao dịch.

| Chỉ số tích lũy toàn phiên | Phase 2 Run 1 | Phase 2 Run 2 |
|---|---:|---:|
| `pg_stat_wal` (`wal_records` / `wal_fpi` / `wal_bytes`) | 4,748,761 / 9,800 / 458.83 MB (437.57 MiB) | 3,577,904 / 9,033 / 356.25 MB (339.74 MiB) |
| `pg_stat_wal` (`wal_buffers_full`) | 0 | 0 |
| `pg_stat_wal` (`wal_write` và `wal_write_time_ms`) | 154,908 (4,685.18 ms) | 144,535 (4,575.15 ms) |
| `pg_stat_wal` (`wal_sync` và `wal_sync_time_ms`) | 124,782 (345,580.66 ms) | 125,566 (342,133.10 ms) |
| `pg_stat_database` (commit / rollback / deadlock) | 740,880 / 337,418 / 0 | 633,691 / 228,179 / 0 |
| `pg_stat_database` (`blks_hit` / `blks_read` và hit ratio) | 23,268,511 / 34 (99.99985%) | 17,240,579 / 34 (99.99980%) |
| `cinema.booking.db.commit` tổng số lần (`TOTAL_TIME`, `MAX`) | 105,596 (346.55 s, max 62.46 ms) | 107,360 (343.22 s, max 85.29 ms) |
| `cinema.booking.db.commit` (`hold` / `abandon` / `pay`) | 52,838 (172.67 s) / 36,310 (124.82 s) / 16,448 (49.07 s) | 53,715 (171.23 s) / 37,177 (124.89 s) / 16,468 (47.11 s) |

### Kết quả `EXPLAIN (ANALYZE, BUFFERS)` cho các index V12 (P2)

| Truy vấn | Index sử dụng | Thời gian thực thi (Run 1 / Run 2) | Số dòng (Run 1 / Run 2) | Buffer hit (Run 1 / Run 2) |
|---|---|---:|---:|---:|
| Q1 liệt kê suất chiếu theo ngày (`GET /api/showtimes?date=...`) | `ix_showtime_starts_at` (V4) kèm filter `status <> 'CANCELLED'` và `Incremental Sort` | 0.105 ms / 0.105 ms | 60 / 60 | 3 / 3 |
| Q2 quét và dọn Hold hết hạn (`showtime_id, status, expires_at`) | `ix_booking_showtime_status_expires` (V12) | 0.064 ms / 0.085 ms | 10 / 10 | 15 / 24 |
| Q3 phân trang lịch sử booking (`ORDER BY created_at DESC, id DESC LIMIT 20`) | `ix_booking_customer_created_desc` (V12) | 0.059 ms / 0.053 ms | 20 / 20 | 23 / 22 |

Cả hai lần chạy cho kế hoạch truy vấn nhất quán. Q2 và Q3 dùng trực tiếp hai index của V12 dưới dạng `Index Scan` (Q3 trả đủ trang 20 dòng trong 0.059 và 0.053 ms không cần `Sort`), còn Q1 trên bộ dữ liệu seed có 0 suất chiếu bị hủy nên planner chọn `ix_showtime_starts_at`, và trong lưu lượng `browse` thực tế truy vấn này được phục vụ hoàn toàn từ tầng cache suất chiếu của Phase 2.

<details>
<summary>Kế hoạch EXPLAIN (ANALYZE, BUFFERS) nguyên văn trên Run 2</summary>

```text
--- Q1: Browse showtimes by date (ix_showtime_scheduled_starts_at) ---
 Incremental Sort  (cost=0.36..6.46 rows=61 width=558) (actual time=0.054..0.076 rows=60 loops=1)
   Sort Key: starts_at, id
   Presorted Key: starts_at
   Full-sort Groups: 2  Sort Method: quicksort  Average Memory: 29kB  Peak Memory: 29kB
   Buffers: shared hit=3
   ->  Index Scan using ix_showtime_starts_at on showtime  (cost=0.29..3.86 rows=61 width=558) (actual time=0.010..0.029 rows=60 loops=1)
         Index Cond: ((starts_at >= '2026-12-08 17:00:00+00'::timestamp with time zone) AND (starts_at < ('2026-12-08 17:00:00+00'::timestamp with time zone + '1 day'::interval)))
         Filter: ((status)::text <> 'CANCELLED'::text)
         Buffers: shared hit=3
 Planning:
   Buffers: shared hit=64
 Planning Time: 0.341 ms
 Execution Time: 0.105 ms

--- Q2: Booking lookup/cleanup by showtime+status+expires (ix_booking_showtime_status_expires) ---
 Index Scan using ix_booking_showtime_status_expires on booking  (cost=0.41..2.64 rows=1 width=16) (actual time=0.019..0.069 rows=10 loops=1)
   Index Cond: ((showtime_id = '70602048-d861-4ab5-bffe-97cfe8350d7c'::uuid) AND ((status)::text = 'PENDING'::text) AND (expires_at <= now()))
   Buffers: shared hit=24
 Planning:
   Buffers: shared hit=42
 Planning Time: 0.317 ms
 Execution Time: 0.085 ms

--- Q3: Customer booking history keyset pagination (ix_booking_customer_created_desc) ---
 Limit  (cost=0.41..20.99 rows=20 width=73) (actual time=0.019..0.041 rows=20 loops=1)
   Buffers: shared hit=22
   ->  Index Scan using ix_booking_customer_created_desc on booking  (cost=0.41..245.27 rows=238 width=73) (actual time=0.018..0.039 rows=20 loops=1)
         Index Cond: (customer_id = 'e6cc3fa7-59b8-4cef-9e5d-9f1fbf0e70d7'::uuid)
         Buffers: shared hit=22
 Planning:
   Buffers: shared hit=17
 Planning Time: 0.129 ms
 Execution Time: 0.053 ms
```

</details>

### Các chỉ số O1 Micrometer khác

| Tên metric Actuator | Số lần ghi nhận (Run 1 / Run 2) | Tổng thời gian (Run 1 / Run 2) | Giá trị lớn nhất (`MAX`) (Run 1 / Run 2) | Ý nghĩa thực tế |
|---|---:|---:|---:|---|
| `cinema.booking.operation` | 440,944 / 334,128 | 5,120.47 s / 1,858.00 s | 374.86 ms / 223.11 ms | Toàn bộ thao tác `hold`, `abandon`, `pay` theo 6 outcome |
| `cinema.booking.db.query` | 1,040,876 / 824,910 | 3,517.02 s / 1,408.33 s | 180.06 ms / 265.13 ms | Đo chi tiết 7 bước truy vấn SQL của quy trình đặt vé |
| `cinema.booking.lock.wait` | 390,545 / 282,138 | 2,134.14 s / 877.68 s | 180.06 ms / 265.13 ms | Thời gian chờ và giữ khóa `showtime_share` |
| `cinema.booking.deadlock.retries` | không khởi tạo | 0 s | 0 ms | Trả HTTP 404 vì có 0 deadlock trong cả hai phiên |
| `cinema.http.conflicts` | 335,348 / 226,768 | không áp dụng | không áp dụng | Phân loại ba lý do `seats_taken`, `customer_has_pending` và `busy` |

## Những thay đổi và cải tiến của Phase 2 so với Phase 1

So với commit `4d40ac3` của nhóm Phase 1, mã nguồn `6028d40` thực hiện các thay đổi ở năm nhóm kỹ thuật.

| Nhóm công việc | Mã hạng mục | Cơ chế kỹ thuật đã triển khai | Tác động đo được và kiểm chứng (`n = 2`) |
|---|---|---|---|
| Hiệu năng truy vấn, bộ nhớ đệm và đường nóng JVM | P1 đến P17 | Chỉ đọc `seat_id` yêu cầu (P1); tinh chỉnh index V12 (P2); cache layout phòng chiếu bất biến (P3); cài `Persistable<UUID>` và bật `reWriteBatchedInserts=true` (P4, P8); bỏ `BEGIN READ ONLY` và cân bằng pool 40/40 (P5); phân trang keyset (P7); xóa N+1 và bật GZIP (P9); chuyển giữ ghế và thanh toán sang `JdbcClient` CTE kèm padding `IN` (P10, P12); cài `BoundedLruCache` chia shard và cache đọc `AccountService.get` (P13); gỡ `ShallowEtagHeaderFilter` khỏi `/api/showtimes` và cache sẵn JSON/template cho `browse` (P11, P14); gộp `FOR SHARE` vào 1-CTE fast path và dọn lapsed holds lười trong `UniqueClaim.hold` (P15); giảm overhead chuỗi filter Security, `FastBearerTokenResolver`, bỏ observation nội bộ `spring.security.*` và cache byte ở `/api/me` (P16); tối ưu kịch bản k6 (`responseType: 'none'` ở `browse.js` và `account.js`, tính `SLOT_OFFSET` theo `book_slot_span`) (P6, P17). | Nâng `max held` của `browse` lên 800 / 800 it/s (2.00x), `book` lên 75 / 75 it/s (1.50x so với Run 1, 100.00% check đạt trên cả 6 step), `contention` lên 800 / 600 it/s (1.50x đến 4.00x), `race` lên 600 / 600 it/s (2.00x đến 3.00x); cắt Java CPU ở `account 1,600` xuống 71.23% / 76.79%; xóa `delete` vô điều kiện khỏi top SQL `contention`; giữ `app.log` sạch 48 INFO, 0 WARN và 0 ERROR suốt 59 step. |
| Kiến trúc mô-đun và xử lý tranh chấp ghế | A1 đến A4, C1 đến C3 | Gom quản lý tồn kho ghế về `SeatInventory` trong `business` (A1 đến A3); giữ lớp `business` thuần JDK theo [ADR 0001](adr/0001-framework-free-business-layer.vi.md) dưới kiểm soát ArchUnit (A4); triển khai và benchmark 4 chiến lược tranh ghế ([ADR 0010](adr/0010-seat-contention-strategies-benchmark-comparison.vi.md), C1); thêm `AntiHoardingGuard` (C2); bổ sung kiểm thử deadlock đa luồng bằng Testcontainers (C3). | Toàn bộ 25 step `contention` và `race` trên hai phiên qua kiểm tra SQL với 0 deadlock và 0 ghế trùng. |
| Bảo mật và độ tin cậy thanh toán | S1 đến S6 | Giới hạn tần suất token bucket Bucket4j ([ADR 0011](adr/0011-token-bucket-rate-limiting.vi.md), S1); access token ngắn hạn, `refresh_token` xoay vòng (V14) và `TokenBlacklist` (S2); thanh toán idempotent theo `Idempotency-Key` trong `payment_transaction` (V13, S3); bảng `audit_log` chỉ nối thêm ghi nguyên tử cùng giao dịch (V15, S4); chống giả mạo `X-Forwarded-For`, giới hạn cache JWT và cổng Swagger (S5); HTTP security headers CSP, HSTS, Referrer-Policy và Permissions-Policy (S6). | Đóng các lỗ hổng High và Medium ở mục Known issues của Phase 1 và vượt qua Gitleaks, Trivy, Newman, Schemathesis trên CI. |
| Sửa lỗi biên và chuẩn hóa hợp đồng API | B1 đến B8, D1 | Chặn tràn số `basePrice` (B1); sửa điều kiện `REFUNDED` trong `findOccupiedSeats` (B2); bắt đúng constraint trùng email (B3); đồng bộ thứ tự lỗi giữa fake in-memory và PostgreSQL (B4); tắt multipart resolver tránh 500 (B5); trả RFC 9457 `application/problem+json` tại `/error` (B6); tắt ép kiểu scalar sang String (B7); chặn ký tự NUL `\u0000` (B8); đồng bộ OpenAPI 3.1 trong [openapi.json](openapi.json) và xóa ký tự lỗi mã hóa (D1). | Các test hồi quy API và fuzzing Schemathesis trên CI chạy xanh không phát sinh HTTP 500. |
| Quan sát, hạ tầng và vá lỗ hổng phụ thuộc | O1 đến O4, DEP1, DEP2 | Bổ sung `BookingMetrics` đo riêng query, commit, lock wait, deadlock retry và `409` (O1); thiết kế [đề xuất kiến trúc đa instance và failover](loadtest-v1.md#triển-khai-đa-instance-và-failover) (O2); hạ log WARN khi mất cuộc đua ghế (O3); hạ sampling tracing xuống `0.1`, access log `WARN` và tái sử dụng meter theo tag (O4); vá CVE ở Tomcat, Jackson và nâng Spring Boot lên `4.1.2` kèm Dockerfile phân tầng, ghim digest và `HEALTHCHECK` (DEP1, DEP2). | Cung cấp đủ số liệu O1 trong `phase2-evidence.txt` và giữ ảnh container sạch lỗ hổng nghiêm trọng. |

## Giới hạn phương pháp đo, yếu tố gây nhiễu và bước tiếp theo

1. **Dao động ở vùng sát bão hòa và kích thước mẫu `n = 2`.** Cả hai phiên Phase 2 chạy trên `Intel Xeon @ 2.20 GHz` (L3 55 MiB) nên 17 trên 28 step chung giữ chênh lệch p95 dưới 10%, đồng thời bốn trên năm scenario chốt cùng ngưỡng bền vững giữa hai phiên (`account` 1,200, `browse` 800, `book` 75, `race` 600), riêng `contention` đạt 800 it/s ở Run 1 và 600 it/s ở Run 2. Kết quả trên một node `AMD EPYC` có thể cho thông lượng CPU cao hơn nhưng chưa xuất hiện trong hai phiên đo này.
2. **Nghẽn mở kết nối TCP ở `account` 1,600 it/s.** Tại 1,600 it/s trên cả hai phiên, k6 mở tối đa 1,607 và 1,618 VU và ghi nhận `http_req_connecting` đỉnh 1,079.02 và 1,083.04 ms dù Java CPU mới ở 71.23% / 76.79% và Tomcat đỉnh chỉ 7 / 4 trên 40 thread. Muốn đo trần CPU thật của `account` trên Kaggle cần tăng `accept-count` hoặc điều chỉnh cách k6 giữ kết nối TCP ở mức trên 1,200 VU.
3. **Biến nhiễu hạ tầng và cấu hình bảo vệ.** Các chỉ số cấp SQL và cache (`account` cache hit 95.97% đến 96.66%, xóa truy vấn `seat` và `showtime` ở `browse`, `findOccupiedSeats` giảm 98.41% đến 99.52%, xóa `delete` dư thừa ở `contention`) chứng minh trực tiếp hiệu quả mã nguồn Phase 2. Thông lượng tổng của `book`, `contention` và `race` chịu tác động gộp từ nâng cấp PostgreSQL 16.15, Spring Boot 4.1.2, bốn cờ JVM, pool 40/40 và việc tắt bốn cờ mặc định (`RATE_LIMIT_ENABLED`, `ANTI_HOARDING_ENABLED`, `TRACING_SAMPLING_PROBABILITY`, `HTTP_ACCESS_LOG_LEVEL`). Trên cấu hình mặc định của sản phẩm, rate limit API 3,000 request mỗi phút sẽ chặn tải trước khi đạt ngưỡng đo.
4. **Giới hạn vật lý `wal_sync` ở `book` và `busy 409` ở `race`.** `wal_sync_time` vẫn chiếm `80.5%` đến `86.1%` thời gian commit ở `book` trên cả hai phiên, nên muốn vượt mốc 75 đến 100 it/s trên một node cần phần cứng đĩa NVMe nhanh hơn hoặc chấp nhận đánh đổi `synchronous_commit = off` ngoài phạm vi an toàn dữ liệu tài chính. Ở `race`, tại 600 it/s tỷ lệ `409` đã chiếm `83.12%` và `82.36%`, rồi tăng lên `91.41%` và `89.76%` kèm 188 và 111 `busy 409` tại 800 it/s, kéo goodput `201` giảm từ đỉnh 7,132 / 7,146 đơn (200 it/s) xuống 4,118 / 4,917 đơn (800 it/s).
5. **Kế hoạch truy vấn Q1 và phạm vi một instance.** Truy vấn Q1 trên dữ liệu seed chọn `ix_showtime_starts_at` vì chưa có suất chiếu bị hủy. Toàn bộ phép đo Kaggle chỉ đại diện cho một API và một PostgreSQL trên 4 vCPU, còn kiểm thử đa instance và failover cần thực hiện trên staging nhiều máy theo [đề xuất kiến trúc đa instance và failover](loadtest-v1.md#triển-khai-đa-instance-và-failover).

## Tái lập

Toàn bộ output thô của cả hai phiên (`env.txt`, `phase2-evidence.txt`, `app.log`, từng thư mục step và biểu đồ) nằm trong tab Output của notebook [duongtung1812/kiem-thu-performance-ktpm](https://www.kaggle.com/code/duongtung1812/kiem-thu-performance-ktpm). Các báo cáo và biểu đồ trong `docs/loadtest-phase2/` được dựng trực tiếp từ hai bộ kết quả đã tải về bằng lệnh dưới đây.

```bash
python3 loadtest/report.py <phase2-run1-results>
python3 loadtest/report.py <phase2-run2-results>
python3 loadtest/charts.py --out docs/loadtest-phase2 \
  phase2-run1=<phase2-run1-results> \
  phase2-run2=<phase2-run2-results>
```
