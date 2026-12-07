# Kết quả kiểm thử hiệu năng Phase 2 trên Kaggle

Notebook Kaggle CPU [duongtung1812/kiem-thu-performance-ktpm](https://www.kaggle.com/code/duongtung1812/kiem-thu-performance-ktpm) đã chạy độc lập hai phiên tại commit `5e5c421` trên nhánh `main` của kho `Duonglt1812/se-phase-02-test` vào ngày 2026-12-07, và cả hai phiên đều hoàn thành đủ năm scenario. Output thô nằm ngoài Git; chỉ báo cáo này và sáu biểu đồ PNG vẽ chồng hai lần chạy trong `docs/loadtest-phase2/` được lưu trong kho mã nguồn. Báo cáo đối chiếu bộ kết quả Phase 2 (`n = 2` lần chạy) với Phase 1 baseline tại commit `4d40ac3` (`n = 2` lần chạy) trong [loadtest-baseline.vi.md](loadtest-baseline.vi.md) và mốc trung gian v1 tại commit `755156f` (`n = 1` lần chạy) trong [loadtest-v1.md](loadtest-v1.md).

## Tóm tắt

![Tóm tắt kết quả kiểm thử Phase 2: step cao nhất còn giữ được của hai lần chạy và năm scenario](loadtest-phase2/summary.png)

| Scenario | Workflow | Phase 1 giữ được, it/s (Run 1 / Run 2) | v1 giữ được, it/s | Phase 2 giữ được, it/s (Run 1 / Run 2) | So với Phase 1 (Run 1 / Run 2) | Hỏng đầu tiên ở Phase 2, it/s (Run 1 / Run 2) | Tầng quá tải đầu tiên ở Phase 2 |
|---|---|---:|---:|---:|---:|---:|---|
| account | Đọc tài khoản của khách hàng đang đăng nhập | 1,200 / 1,200 | 1,200 | 1,600 / 1,600 | +33.33% / +33.33% | 2,400 / 2,400 | Rơi iteration ở k6 (`WARM_VUS = 512`) khi p95 còn 166.46 / 102.01 ms, Tomcat đỉnh 3 / 4 trên 40, PostgreSQL CPU 0.73% / 0.70% |
| browse | Liệt kê suất chiếu và mở một sơ đồ ghế | 400 / 400 | 800 | 800 / 1,200 | +100.00% / +200.00% | 1,200 / 1,600 | Run 1 vượt p95 đúng 9.87 ms ở 1,200 it/s (209.87 ms, 0 dropped); Run 2 giữ trọn 1,200 it/s (2,400 RPS, p95 34.20 ms) và chạm trần Java 182.39% tại 1,600 it/s |
| book | Giữ một ghế chưa dùng và thanh toán | 50 / none | 75 | 100 / 100 | +100.00% / n/a | 150 / 150 | Rơi 127 / 75 iteration do đồng bộ đĩa ghi WAL (`iowait` 15.66% / 22.28%); p95 chỉ 5.07 / 7.77 ms |
| contention | Nhiều khách hàng cùng thử đặt 10 ghế cố định đang bị Hold | 200 / 400 | 600 | 800 / 800 | +300.00% / +100.00% | 1,200 / 1,200 | Bão hòa CPU trên 3 core chia sẻ (278.85% / 269.97%), Tomcat 40/40 và 61,256 / 72,004 rollback tại 1,200 it/s |
| race | Khách hàng giành cùng các ghế trống, bên thắng bỏ đơn ngay | 200 / 300 | 600 | 800 / 800 | +300.00% / +166.67% | 1,200 / 1,200 | Bão hòa CPU trên 3 core chia sẻ (279.51% / 282.68%), Tomcat 40/40 và 54,066 / 68,967 rollback; goodput `201` ở 400 it/s đạt 10,939 / 7,880 đơn |

Bốn trên năm scenario đạt cùng mức max sustainable throughput giữa hai lần chạy (`0%` chênh lệch), riêng `browse` đạt 800 it/s ở Run 1 (`Intel Xeon @ 2.20 GHz`) và 1,200 it/s ở Run 2 (`AMD EPYC 7B12`). Toàn bộ 28 step `contention` (14 step) và `race` (14 step) qua kiểm tra SQL với 0 ghế trùng và 0 deadlock. Trên cả 22 điểm tốc độ chung với Phase 1 baseline, p95 của Phase 2 ở cả Run 1 lẫn Run 2 đều thấp hơn cả hai lần chạy Phase 1 (từ `-8.04%` đến `-99.94%`).

## Output nhận được ở Phase 2

Hai lần chạy ghi hai bộ output độc lập vào thư mục `results/` của Kaggle, mỗi lần chạy gồm 33 step có đo (`account` 8 step, `browse` 7 step, `book` 4 step, `contention` 7 step, `race` 7 step), 5 thư mục `warmup` và 4 thư mục `login`.

| Thành phần trong `results/` | Quy mô trên cả hai lần chạy (`Run 1` và `Run 2`) | Vai trò trong báo cáo |
|---|---|---|
| `env.txt` | 2 file (105 dòng mỗi file) ghi commit `5e5c421`, phần cứng (`Intel Xeon @ 2.20 GHz` ở Run 1, `AMD EPYC 7B12` ở Run 2), affinity CPU 0 và 1 đến 3, cờ JVM, tham số PostgreSQL 16.15 và cờ runtime | Xác minh điều kiện phần cứng khác nhau giữa hai phiên Kaggle và tính nhất quán phần mềm |
| `phase2-evidence.txt` | 2 file (308 dòng mỗi file) chứa bảng `pg_stat_wal` và `cinema.booking.db.commit` theo từng step, chỉ số Actuator O1 và 3 kế hoạch `EXPLAIN (ANALYZE, BUFFERS)` cho các index V12 | Bằng chứng trực tiếp cho Issue #44 (P2, P4 và O1) |
| `app.log` | 2 file, mỗi file có đúng 48 dòng JSON thuần lúc khởi động (`48 INFO`, `0 WARN`, `0 ERROR`); hoàn toàn không có 224,724 dòng cảnh báo `HHH100503` như v1 | Chứng minh dịch vụ sạch lỗi và hết cảnh báo JDBC batch khi rollback |
| `<scenario>/<rate>/summary.json` | 66 file JSON (33 mỗi lần chạy) ghi phân vị độ trễ, throughput, check, dropped và bộ đếm `409` của k6 | Đầu vào cho `report.py` và `charts.py` |
| `<scenario>/<rate>/telemetry.csv` | 66 file CSV lấy mẫu mỗi giây CPU của Java, PostgreSQL, k6, `iowait`, Hikari, Tomcat busy, GC pause và PostgreSQL wait | Xác định tầng quá tải đầu tiên ở mỗi step |
| `<scenario>/<rate>/statements.csv` | 66 file CSV ghi 20 câu SQL có tổng thời gian cao nhất từ `pg_stat_statements` | Đo dịch chuyển chi phí SQL trên đường nóng |
| `<scenario>/<rate>/database.json` | 66 file JSON ghi hiệu số `deadlocks` và `rollbacks` của PostgreSQL | Kiểm chứng 0 deadlock ở mọi mức tải |
| `<scenario>/<rate>/phase2_metrics.json` | 66 file JSON ghi hiệu số `cinema.booking.db.commit` và `pg_stat_wal` theo từng step | Đo tỷ lệ `wal_sync / commit` giữa hai loại đĩa ảo Kaggle |
| `<scenario>/<rate>/verification.txt` | 28 file (14 step mỗi lần chạy) đối chiếu HTTP `201`, abandon và `409` với bảng `booked_seat` | Chứng minh không có ghế đặt trùng ở cả hai phiên |
| `charts/*.png` | Vẽ chồng `phase2-run1` và `phase2-run2` qua `loadtest/charts.py` vào 6 file PNG trong `docs/loadtest-phase2/` | Hiển thị trực quan biên dao động giữa hai lần chạy Phase 2 |

## Môi trường và phương pháp đo

Giao thức đo giữ nguyên [ADR 0003](adr/0003-load-test-on-kaggle-without-docker.vi.md) và [ADR 0007](adr/0007-capacity-baseline-by-stepped-arrival-rate-runs.vi.md). Mỗi scenario chạy warm-up 50 it/s không đo, chạy các step 60 giây từ 50 đến tối đa 6,400 it/s theo bội số 2, rồi thử một step ở điểm giữa sau step hỏng đầu tiên. Step bị tính `broke` khi p95 vượt 200 ms, lỗi ngoài dự kiến trên 1%, check dưới 99%, có dropped iteration hoặc tốc độ đạt dưới 95% mục tiêu.

| Hạng mục | Phase 1 baseline (`4d40ac3`, n=2) | v1 (`755156f`, n=1) | Phase 2 Run 1 (`5e5c421`) | Phase 2 Run 2 (`5e5c421`) |
|---|---|---|---|---|
| Commit mã nguồn | `4d40ac3add0fa3f8d26e8a2ac8cc4ef5fa138e45` | `755156f2203c365a4ca86ae952de745a67c8835e` | `5e5c42160060afa3f2f0a77adfa9ad27d3bd4de7` | `5e5c42160060afa3f2f0a77adfa9ad27d3bd4de7` |
| CPU phần cứng | 4 CPU, Intel Xeon @ 2.20 GHz, 31 GiB RAM | 4 CPU, Intel Xeon @ 2.20 GHz, 31 GiB RAM | 4 CPU, Intel Xeon @ 2.20 GHz, 31 GiB RAM (L3 55 MiB) | 4 CPU, AMD EPYC 7B12, 31 GiB RAM (L3 16 MiB, L2 1 MiB) |
| CPU affinity | CPU 0 k6; CPU 1 đến 3 app và PostgreSQL | CPU 0 k6; CPU 1 đến 3 app và PostgreSQL | CPU 0 k6; CPU 1 đến 3 app và PostgreSQL | CPU 0 k6; CPU 1 đến 3 app và PostgreSQL |
| Runtime và stack | OpenJDK 21.0.12.1, không JVM flag, Spring Boot 4.0.x | OpenJDK 21.0.12.1, 4 JVM flag, Spring Boot 4.0.x | OpenJDK 21.0.12.1, 4 JVM flag, Spring Boot 4.1.2, Tomcat 11.0.27, Hibernate 7.4.13.Final | Giống Run 1 |
| Cơ sở dữ liệu | PostgreSQL 14.24 mặc định | PostgreSQL 16.15 tinh chỉnh WAL và buffer | PostgreSQL 16.15 tinh chỉnh WAL và buffer, thêm `reWriteBatchedInserts=true` | Giống Run 1 |
| Pool và thread | Hikari 10, Tomcat 200 | Hikari 40, Tomcat 40 | Hikari 40, Tomcat 40 | Giống Run 1 |
| Kịch bản k6 | Parse JSON ở 5 scenario; `preAllocatedVUs` tới 2,000 | `responseType: 'none'` ở `account.js` và `browse.js`; `WARM_VUS = 512` | Giữ nguyên script v1 | Giữ nguyên script v1 |
| Cờ nghiệp vụ | Chưa có rate limit, anti-hoarding hay tracing | Tắt rate limit, anti-hoarding, tracing `0.0`, log `WARN` | Tắt rate limit, anti-hoarding, tracing `0.0`, log `WARN` | Giống Run 1 |

<details>
<summary>Metadata của hai phiên Kaggle trong env.txt và app.log</summary>

| Mục | Phase 2 Run 1 | Phase 2 Run 2 |
|---|---|---|
| Kernel Kaggle | `duongtung1812/kiem-thu-performance-ktpm` | `duongtung1812/kiem-thu-performance-ktpm` |
| Thời điểm khởi động service | `2026-12-07 06:55:32 UTC` (sẵn sàng sau 15.615 s) | `2026-12-07 08:20:21 UTC` (sẵn sàng sau 11.277 s) |
| Thời điểm ghi `env.txt` | `2026-12-07 07:40:38 UTC` | `2026-12-07 09:03:27 UTC` |
| Tham số chạy | `GIT_REF=main`, `SCENARIO=all`, `START_RATE=50`, `MAX_RATE=6400`, `DURATION=60s` | Giống Run 1 |
| Cấu hình PostgreSQL | `shared_buffers=1GB`, `effective_cache_size=4GB`, `work_mem=16MB`, `random_page_cost=1.1`, `wal_writer_delay=50ms`, `commit_delay=100`, `commit_siblings=3`, `checkpoint_completion_target=0.9`, `track_io_timing=on`, `track_wal_io_timing=on` | Giống Run 1 |
| Thống kê `app.log` | 48 dòng JSON (48 `INFO`, 0 `WARN`, 0 `ERROR`) | 48 dòng JSON (48 `INFO`, 0 `WARN`, 0 `ERROR`) |

</details>

## Kết quả chi tiết theo từng scenario

### Account

![Biểu đồ chồng của scenario account trên hai lần chạy Phase 2](loadtest-phase2/account.png)

| Run | mục tiêu it/s | đạt it/s | RPS | p50 ms | p95 ms | p99 ms | lỗi | checks | dropped | busy 409 | kết quả |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Run 1 | 50 | 50.0 | 50.0 | 1.01 | 1.50 | 2.92 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 100 | 100.0 | 100.0 | 0.77 | 1.09 | 2.27 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 200 | 200.0 | 200.0 | 0.53 | 0.79 | 2.26 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 400 | 400.0 | 400.0 | 0.45 | 0.76 | 2.64 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 800 | 800.0 | 800.0 | 0.43 | 1.33 | 5.92 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 1,600 | 1,600.3 | 1,600.3 | 0.52 | 10.99 | 92.91 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 2,400 | 2,370.4 | 2,370.4 | 0.56 | 166.46 | 247.23 | 0.00% | 100.00% | 1,778 | 0 | broke: dropped iterations |
| Run 1 | 3,200 | 3,024.7 | 3,024.7 | 0.68 | 211.31 | 291.89 | 0.00% | 100.00% | 10,520 | 0 | broke: p95 > 200 ms, dropped iterations, achieved < 95% of target |
| Run 2 | 50 | 50.0 | 50.0 | 1.19 | 1.70 | 2.61 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 100 | 100.0 | 100.0 | 1.04 | 1.39 | 2.33 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 200 | 200.0 | 200.0 | 0.90 | 1.18 | 2.39 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 400 | 400.0 | 400.0 | 0.81 | 1.16 | 2.40 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 800 | 800.0 | 800.0 | 0.68 | 1.34 | 3.40 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 1,600 | 1,600.0 | 1,600.0 | 0.64 | 4.15 | 38.77 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 2,400 | 2,390.5 | 2,390.5 | 0.69 | 102.01 | 185.48 | 0.00% | 100.00% | 569 | 0 | broke: dropped iterations |
| Run 2 | 3,200 | 3,108.8 | 3,108.8 | 0.71 | 168.80 | 229.54 | 0.00% | 100.00% | 5,473 | 0 | broke: dropped iterations |

Cả hai lần chạy cùng giữ được 1,600 it/s (p95 là 10.99 ms ở Run 1 và 4.15 ms ở Run 2), tăng 33.33% so với mức 1,200 it/s của Phase 1 và v1. Cache đọc `AccountService.get` (P13, TTL 30 giây trên `BoundedLruCache` chia shard) giữ số truy vấn `account` tại 1,600 it/s ở mức 2,464 lần (Run 1, cache hit 97.43%) và 2,482 lần (Run 2, cache hit 97.41%) thay cho 95,591 và 95,774 lần ở Phase 1. Tại 2,400 it/s, số truy vấn DB chỉ còn đúng 2,433 lần trên cả hai phiên (cache hit 98.29% và 98.30%), p95 đạt 166.46 ms và 102.01 ms, nhưng cả hai phiên đều hỏng chỉ vì dropped iteration (1,778 và 569). Nguyên nhân tiếp tục nằm ở `account.js` giới hạn `WARM_VUS = 512`, làm `http_req_connecting` lên tới 141.79 ms và 115.05 ms khi k6 mở thêm kết nối TCP giữa chừng, trong khi Tomcat đỉnh mới là 3 và 4 trên 40 thread, Hikari pending bằng 0 và PostgreSQL CPU dưới 1%.

| Tại 2,400 it/s | Run 1 | Run 2 |
|---|---:|---:|
| Java CPU % | 91.63 | 106.37 |
| PostgreSQL CPU % | 0.73 | 0.70 |
| k6 CPU % | 60.06 | 62.99 |
| iowait % | 0.03 | 0.07 |
| Hikari active / pending đỉnh / acquire ms | 0.00 / 0 / 0.03 | 0.04 / 0 / 0.02 |
| Thread Tomcat bận, đỉnh | 3 | 4 |
| Tổng GC pause ms | 84 | 69 |
| Wait của PostgreSQL: CPU / Lock / LWLock / IO / khác | 0.00 / 0.00 / 0.00 / 0.00 / 0.00 | 0.00 / 0.00 / 0.00 / 0.00 / 0.00 |
| Deadlock / rollback | 0 / 0 | 0 / 0 |

<details>
<summary>Các câu SQL tốn nhất của account tại 2,400 it/s</summary>

| Run | Số lần gọi | Tổng ms | Trung bình ms | Đoạn truy vấn đã chuẩn hóa |
|---|---:|---:|---:|---|
| Run 1 | 2,433 | 49 | 0.020 | `select id, email, password_hash, full_name, role from account where id = $1` |
| Run 1 | 1 | 1 | 0.617 | `insert into refresh_token (account_id,created_at,expires_at,family_id,replaced_by_token_id,revoked_at,token_hash,id) values ($1,$2,$3,$4,$5,$6,$7,$8)` |
| Run 1 | 1 | 0 | 0.026 | `select id, email, password_hash, full_name, role from account where email = $1` |
| Run 2 | 2,433 | 52 | 0.021 | `select id, email, password_hash, full_name, role from account where id = $1` |
| Run 2 | 1 | 0 | 0.138 | `insert into refresh_token (account_id,created_at,expires_at,family_id,replaced_by_token_id,revoked_at,token_hash,id) values ($1,$2,$3,$4,$5,$6,$7,$8)` |
| Run 2 | 1 | 0 | 0.056 | `select id, email, password_hash, full_name, role from account where email = $1` |

</details>

### Browse

![Biểu đồ chồng của scenario browse trên hai lần chạy Phase 2](loadtest-phase2/browse.png)

| Run | mục tiêu it/s | đạt it/s | RPS | p50 ms | p95 ms | p99 ms | lỗi | checks | dropped | busy 409 | kết quả |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Run 1 | 50 | 50.0 | 100.0 | 0.97 | 1.30 | 2.67 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 100 | 100.0 | 200.0 | 0.78 | 1.10 | 2.67 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 200 | 200.0 | 400.0 | 0.66 | 1.02 | 3.03 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 400 | 400.0 | 800.0 | 0.64 | 1.66 | 4.51 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 800 | 800.0 | 1,600.0 | 0.70 | 5.65 | 44.05 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 1,200 | 1,200.0 | 2,400.0 | 1.06 | 209.87 | 275.95 | 0.00% | 100.00% | 0 | 0 | broke: p95 > 200 ms |
| Run 1 | 1,600 | 1,548.2 | 3,096.4 | 67.95 | 593.07 | 747.85 | 0.00% | 100.00% | 3,110 | 0 | broke: p95 > 200 ms, dropped iterations |
| Run 2 | 50 | 50.0 | 100.0 | 1.34 | 1.75 | 2.88 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 100 | 100.0 | 200.0 | 1.28 | 1.69 | 2.90 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 200 | 200.0 | 400.0 | 1.17 | 1.61 | 2.94 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 400 | 400.0 | 800.0 | 1.07 | 1.76 | 3.72 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 800 | 800.0 | 1,600.0 | 0.93 | 3.03 | 14.71 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 1,200 | 1,200.0 | 2,400.0 | 0.96 | 34.20 | 111.25 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 1,600 | 1,597.5 | 3,195.0 | 2.01 | 332.16 | 418.09 | 0.00% | 100.00% | 151 | 0 | broke: p95 > 200 ms, dropped iterations |

Browse giữ được 800 it/s (1,600.0 RPS) ở Run 1 và lên tới 1,200 it/s (2,400.0 RPS, p95 chỉ 34.20 ms) ở Run 2, so với mức 400 it/s ở Phase 1 (+100.00% và +200.00%) và 800 it/s ở v1. Ở cả hai lần chạy, tối ưu P11 (cache danh sách suất chiếu theo ngày, cache danh sách ghế đã tính giá và header ETag/Cache-Control) xóa bỏ hoàn toàn hai truy vấn `showtime` khỏi top SQL (vốn tốn 11,034 ms và 1,552 ms ở v1). Toàn bộ tải SQL của `browse` tại 1,200 it/s chỉ còn duy nhất câu đọc `booked_seat` (72,002 lần gọi tốn 607 ms ở Run 1 và 693 ms ở Run 2, tức 0.008 đến 0.010 ms mỗi lần gọi), kéo PostgreSQL CPU tại 1,200 it/s từ 73.06% ở v1 xuống 19.47% và 20.25%. Run 1 hỏng sớm ở 1,200 it/s chỉ vì vượt p95 đúng 9.87 ms (`209.87 ms`, 0 dropped), trong khi Run 2 trên CPU AMD EPYC giữ chắc 1,200 it/s (`34.20 ms`) và chỉ hỏng ở 1,600 it/s (3,195.0 RPS) khi Java dùng 182.39% CPU và k6 dùng 81.11% CPU.

| Tại step hỏng đầu tiên | Run 1 tại 1,200 it/s | Run 2 tại 1,600 it/s |
|---|---:|---:|
| Java CPU % | 165.30 | 182.39 |
| PostgreSQL CPU % | 19.47 | 24.47 |
| k6 CPU % | 66.52 | 81.11 |
| iowait % | 0.02 | 0.01 |
| Hikari active / pending đỉnh / acquire ms | 0.31 / 0 / 0.00 | 0.60 / 0 / 0.01 |
| Thread Tomcat bận, đỉnh | 18 | 24 |
| Tổng GC pause ms | 187 | 174 |
| Wait của PostgreSQL: CPU / Lock / LWLock / IO / khác | 0.00 / 0.00 / 0.00 / 0.00 / 0.12 | 0.00 / 0.00 / 0.00 / 0.00 / 0.12 |
| Deadlock / rollback | 0 / 0 | 0 / 0 |

<details>
<summary>Các câu SQL tốn nhất của browse tại step hỏng đầu tiên</summary>

| Run | Số lần gọi | Tổng ms | Trung bình ms | Đoạn truy vấn đã chuẩn hóa |
|---|---:|---:|---:|---|
| Run 1 (1,200 it/s) | 72,002 | 607 | 0.008 | `select s.seat_id, b.status from booked_seat s join booking b on b.id = s.booking_id where s.showtime_id = $1 and (b.status in ('CONFIRMED', 'REFUNDED') or (b.status = 'PENDING' and b.expires_at > $2))` |
| Run 1 (1,200 it/s) | 1 | 0 | 0.463 | `insert into refresh_token (account_id,created_at,expires_at,family_id,replaced_by_token_id,revoked_at,token_hash,id) values ($1,$2,$3,$4,$5,$6,$7,$8)` |
| Run 2 (1,600 it/s) | 95,852 | 872 | 0.009 | `select s.seat_id, b.status from booked_seat s join booking b on b.id = s.booking_id where s.showtime_id = $1 and (b.status in ('CONFIRMED', 'REFUNDED') or (b.status = 'PENDING' and b.expires_at > $2))` |
| Run 2 (1,600 it/s) | 1 | 0 | 0.167 | `insert into refresh_token (account_id,created_at,expires_at,family_id,replaced_by_token_id,revoked_at,token_hash,id) values ($1,$2,$3,$4,$5,$6,$7,$8)` |

</details>

### Book

![Biểu đồ chồng của scenario book trên hai lần chạy Phase 2](loadtest-phase2/book.png)

| Run | mục tiêu it/s | đạt it/s | RPS | p50 ms | p95 ms | p99 ms | lỗi | checks | dropped | busy 409 | kết quả |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Run 1 | 50 | 50.0 | 100.0 | 3.49 | 4.79 | 7.06 | 0.00% | 99.98% | 0 | 0 | held |
| Run 1 | 100 | 100.0 | 200.0 | 3.01 | 4.51 | 68.46 | 0.00% | 99.99% | 0 | 0 | held |
| Run 1 | 150 | 147.9 | 295.8 | 2.93 | 5.07 | 133.50 | 0.00% | 100.00% | 127 | 0 | broke: dropped iterations |
| Run 1 | 200 | 195.6 | 391.2 | 2.93 | 6.27 | 175.65 | 0.00% | 100.00% | 263 | 0 | broke: dropped iterations |
| Run 2 | 50 | 50.0 | 100.0 | 5.31 | 6.72 | 9.96 | 0.00% | 99.98% | 0 | 0 | held |
| Run 2 | 100 | 100.0 | 200.0 | 4.80 | 6.41 | 27.16 | 0.00% | 99.99% | 0 | 0 | held |
| Run 2 | 150 | 148.8 | 297.5 | 4.48 | 7.77 | 150.71 | 0.00% | 100.00% | 75 | 0 | broke: dropped iterations |
| Run 2 | 200 | 196.7 | 393.3 | 5.29 | 8.24 | 136.47 | 0.00% | 100.00% | 201 | 0 | broke: dropped iterations |

Book giữ chắc chắn 100 it/s (200.0 RPS) trên cả hai lần chạy (p95 là 4.51 ms và 6.41 ms), gấp đôi Phase 1 Run 1 (50 it/s; Phase 1 Run 2 hỏng tại 50 it/s) và cao hơn v1 (+33.33% từ 75 it/s). Hai truy vấn CTE gộp trong P10 và P12 (`with ins_booking ... insert into booked_seat` ở bước giữ ghế và `WITH updated AS ... ins_tx AS (INSERT INTO payment_transaction ...)` ở bước thanh toán) xóa bỏ truy vấn đọc bảng `seat` và truy vấn đọc lại `booking`, kéo thời gian thực thi câu SQL xuống 0.186 đến 0.250 ms/lần tại 150 it/s. Dù vậy, ở 150 it/s cả hai lần chạy đều hỏng chỉ vì dropped iteration (127 và 75) trong khi CPU chưa vượt 35% và không có hàng đợi Hikari. Tín hiệu nghẽn vẫn nằm ở I/O đồng bộ `wal_sync`, với `iowait` lên 15.66% (Run 1) và 22.28% (Run 2), còn `wal_sync_time` ở 150 it/s tốn 25,209.1 ms và 38,622.3 ms. Tương tự Phase 1 và v1, các step 50, 100 và 200 it/s đều có đúng 1 check thất bại `409 Seat already taken` (trên 6,001, 12,001 và 23,475 đến 23,600 lần check) vì pha `warmup` chạy 3,001 iteration trong khi `SLOT_OFFSET` trong `loadtest/kaggle.ipynb` chỉ cộng `50 * 60 = 3,000`.

| Tại 150 it/s | Run 1 | Run 2 |
|---|---:|---:|
| Java CPU % | 24.13 | 33.84 |
| PostgreSQL CPU % | 15.69 | 23.55 |
| k6 CPU % | 16.41 | 19.20 |
| iowait % | 15.66 | 22.28 |
| Hikari active / pending đỉnh / acquire ms | 1.38 / 0 / 0.00 | 1.20 / 0 / 0.01 |
| Thread Tomcat bận, đỉnh | 25 | 5 |
| Tổng GC pause ms | 21 | 17 |
| Wait của PostgreSQL: CPU / Lock / LWLock / IO / khác | 0.12 / 0.00 / 0.05 / 0.52 / 0.11 | 0.09 / 0.00 / 0.18 / 0.75 / 0.09 |
| Deadlock / rollback | 0 / 0 | 0 / 0 |

<details>
<summary>Các câu SQL tốn nhất của book tại 150 it/s</summary>

| Run | Số lần gọi | Tổng ms | Trung bình ms | Đoạn truy vấn đã chuẩn hóa |
|---|---:|---:|---:|---|
| Run 1 | 8,874 | 1,848 | 0.208 | `WITH updated AS ( UPDATE booking SET status = 'CONFIRMED' ... ), seats AS (...), ins_tx AS ( INSERT INTO payment_transaction ... ) SELECT ...` |
| Run 1 | 8,874 | 1,650 | 0.186 | `with ins_booking as ( insert into booking ... ) insert into booked_seat ... cross join unnest(cast($8 as uuid[]), cast($9 as bigint[]))` |
| Run 1 | 8,874 | 206 | 0.023 | `select status from showtime where id = $1 for share` |
| Run 1 | 8,874 | 121 | 0.014 | `delete from booking b where ... and b.status = 'PENDING' and b.expires_at <= $4` |
| Run 2 | 8,926 | 2,231 | 0.250 | `WITH updated AS ( UPDATE booking SET status = 'CONFIRMED' ... ), seats AS (...), ins_tx AS ( INSERT INTO payment_transaction ... ) SELECT ...` |
| Run 2 | 8,926 | 1,956 | 0.219 | `with ins_booking as ( insert into booking ... ) insert into booked_seat ... cross join unnest(cast($8 as uuid[]), cast($9 as bigint[]))` |
| Run 2 | 8,926 | 321 | 0.036 | `select status from showtime where id = $1 for share` |
| Run 2 | 8,926 | 170 | 0.019 | `delete from booking b where ... and b.status = 'PENDING' and b.expires_at <= $4` |

</details>

### Contention

![Biểu đồ chồng của scenario contention trên hai lần chạy Phase 2](loadtest-phase2/contention.png)

| Run | mục tiêu it/s | đạt it/s | RPS | p50 ms | p95 ms | p99 ms | lỗi | checks | dropped | busy 409 | kết quả |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Run 1 | 50 | 50.0 | 50.0 | 2.90 | 3.67 | 5.53 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 100 | 100.0 | 100.0 | 2.48 | 3.28 | 5.00 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 200 | 200.0 | 200.0 | 2.16 | 3.14 | 5.73 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 400 | 400.0 | 400.0 | 2.24 | 4.00 | 8.39 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 800 | 800.0 | 800.0 | 3.28 | 28.34 | 78.11 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 1,200 | 1,021.8 | 1,021.8 | 1,436.93 | 2,444.02 | 2,752.64 | 0.00% | 100.00% | 10,695 | 0 | broke: p95 > 200 ms, dropped iterations, achieved < 95% of target |
| Run 1 | 1,600 | 1,027.2 | 1,027.2 | 1,966.57 | 2,489.80 | 2,703.73 | 0.00% | 100.00% | 34,373 | 0 | broke: p95 > 200 ms, dropped iterations, achieved < 95% of target |
| Run 2 | 50 | 50.0 | 50.0 | 3.55 | 4.57 | 5.76 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 100 | 100.0 | 100.0 | 3.39 | 4.30 | 5.65 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 200 | 200.0 | 200.0 | 3.23 | 4.38 | 5.87 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 400 | 400.0 | 400.0 | 2.99 | 4.43 | 7.12 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 800 | 800.0 | 800.0 | 2.99 | 8.46 | 17.81 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 1,200 | 1,200.0 | 1,200.0 | 8.33 | 316.80 | 511.20 | 0.00% | 100.00% | 0 | 0 | broke: p95 > 200 ms |
| Run 2 | 1,600 | 1,285.9 | 1,285.9 | 1,553.09 | 1,841.34 | 1,952.43 | 0.00% | 100.00% | 18,846 | 0 | broke: p95 > 200 ms, dropped iterations, achieved < 95% of target |

Cả hai lần chạy contention cùng giữ chắc 800 it/s (p95 là 28.34 ms ở Run 1 và 8.46 ms ở Run 2), gấp 4 lần Phase 1 Run 1 (200 it/s), gấp đôi Phase 1 Run 2 (400 it/s) và cao hơn v1 (+33.33% từ 600 it/s). Ở tải thấp 50 it/s, việc chuyển `UniqueClaim.hold` sang `JdbcClient` và toán tử mảng `= any` (P12) hạ p95 xuống 3.67 ms và 4.57 ms so với 15.72 ms của v1. Tại 800 it/s, truy vấn kiểm tra ghế đang giữ `findOccupiedSeats` chỉ tốn 0.026 ms (Run 1) và 0.021 ms (Run 2) mỗi lần gọi so với 6.646 ms và 2.825 ms ở Phase 1 (`-99.61%` đến `-99.08%`). Tại 1,200 it/s, Run 1 dừng ở 1,021.8 it/s (p95 2,444.02 ms) còn Run 2 trên AMD EPYC vẫn giữ trọn tốc độ 1,200.0 it/s (0 dropped, p95 316.80 ms) trước khi bão hòa ở 1,285.9 it/s tại 1,600 it/s. Tại step hỏng 1,200 it/s, cả 40 thread Tomcat bận, Java và PostgreSQL dùng tổng 278.85% (Run 1) và 269.97% (Run 2) CPU trên 3 core chia sẻ, và xảy ra 61,256 / 72,004 rollback với 0 deadlock. Toàn bộ 14 step ở hai phiên đều qua kiểm tra SQL với đúng 10 dòng `booked_seat` và 0 ghế trùng.

| Tại 1,200 it/s | Run 1 | Run 2 |
|---|---:|---:|
| Java CPU % | 120.18 | 126.40 |
| PostgreSQL CPU % | 158.67 | 143.57 |
| k6 CPU % | 67.24 | 60.80 |
| iowait % | 0.29 | 0.44 |
| Hikari active / pending đỉnh / acquire ms | 29.25 / 0 / 0.00 | 13.17 / 0 / 0.00 |
| Thread Tomcat bận, đỉnh | 40 | 40 |
| Tổng GC pause ms | 190 | 109 |
| Wait của PostgreSQL: CPU / Lock / LWLock / IO / khác | 1.64 / 0.00 / 0.18 / 0.00 / 0.73 | 1.02 / 0.00 / 0.00 / 0.00 / 0.31 |
| Deadlock / rollback | 0 / 61,256 | 0 / 72,004 |

<details>
<summary>Các câu SQL tốn nhất của contention tại 1,200 it/s</summary>

| Run | Số lần gọi | Tổng ms | Trung bình ms | Đoạn truy vấn đã chuẩn hóa |
|---|---:|---:|---:|---|
| Run 1 | 61,306 | 9,653 | 0.157 | `select status from showtime where id = $1 for share` |
| Run 1 | 61,306 | 8,984 | 0.147 | `delete from booking b where (b.customer_id = $1 or b.id in (select s.booking_id from booked_seat s where s.showtime_id = $2 and s.seat_id = any ($3))) and b.status = 'PENDING' and b.expires_at <= $4` |
| Run 1 | 58,229 | 3,255 | 0.056 | `select s.seat_id from booked_seat s join booking b on b.id = s.booking_id where s.showtime_id = $1 and s.seat_id = any ($2) and (b.status in ('CONFIRMED', 'REFUNDED') or (b.status = 'PENDING' and b.expires_at > $3))` |
| Run 1 | 3,067 | 104 | 0.034 | `select b.id from booking b where b.customer_id = $1 and b.status = 'PENDING' and b.expires_at > $2 limit 1` |
| Run 2 | 72,001 | 7,055 | 0.098 | `delete from booking b where (b.customer_id = $1 or b.id in (select s.booking_id from booked_seat s where s.showtime_id = $2 and s.seat_id = any ($3))) and b.status = 'PENDING' and b.expires_at <= $4` |
| Run 2 | 72,001 | 4,032 | 0.056 | `select status from showtime where id = $1 for share` |
| Run 2 | 67,292 | 1,817 | 0.027 | `select s.seat_id from booked_seat s join booking b on b.id = s.booking_id where s.showtime_id = $1 and s.seat_id = any ($2) and (b.status in ('CONFIRMED', 'REFUNDED') or (b.status = 'PENDING' and b.expires_at > $3))` |
| Run 2 | 4,699 | 61 | 0.013 | `select b.id from booking b where b.customer_id = $1 and b.status = 'PENDING' and b.expires_at > $2 limit 1` |

</details>

<details>
<summary>Kiểm tra SQL theo từng step của contention (14/14 PASS)</summary>

| Run | mục tiêu | 201 đã tạo | đã bỏ | tổng 409 | ghế đã có người lấy | pending | busy | trống lại | dòng đã đặt | trùng | kết quả |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Run 1 | 50 | 10 | 0 | 2,991 | 1,845 | 1,146 | 0 | 0 | 10 | 0 | PASS |
| Run 1 | 100 | 10 | 0 | 5,991 | 4,244 | 1,747 | 0 | 0 | 10 | 0 | PASS |
| Run 1 | 200 | 10 | 0 | 11,991 | 9,645 | 2,346 | 0 | 0 | 10 | 0 | PASS |
| Run 1 | 400 | 10 | 0 | 23,991 | 21,044 | 2,947 | 0 | 0 | 10 | 0 | PASS |
| Run 1 | 800 | 10 | 0 | 47,992 | 44,429 | 3,563 | 0 | 0 | 10 | 0 | PASS |
| Run 1 | 1,200 | 10 | 0 | 61,296 | 58,229 | 3,067 | 0 | 0 | 10 | 0 | PASS |
| Run 1 | 1,600 | 10 | 0 | 61,619 | 59,412 | 2,207 | 0 | 0 | 10 | 0 | PASS |
| Run 2 | 50 | 10 | 0 | 2,991 | 1,845 | 1,146 | 0 | 0 | 10 | 0 | PASS |
| Run 2 | 100 | 10 | 0 | 5,991 | 4,245 | 1,746 | 0 | 0 | 10 | 0 | PASS |
| Run 2 | 200 | 10 | 0 | 11,991 | 9,645 | 2,346 | 0 | 0 | 10 | 0 | PASS |
| Run 2 | 400 | 10 | 0 | 23,991 | 21,045 | 2,946 | 0 | 0 | 10 | 0 | PASS |
| Run 2 | 800 | 10 | 0 | 47,991 | 44,439 | 3,552 | 0 | 0 | 10 | 0 | PASS |
| Run 2 | 1,200 | 10 | 0 | 71,991 | 67,292 | 4,699 | 0 | 0 | 10 | 0 | PASS |
| Run 2 | 1,600 | 10 | 0 | 77,145 | 74,391 | 2,754 | 0 | 0 | 10 | 0 | PASS |

</details>

### Race

![Biểu đồ chồng của scenario race trên hai lần chạy Phase 2](loadtest-phase2/race.png)

| Run | mục tiêu it/s | đạt it/s | RPS | p50 ms | p95 ms | p99 ms | lỗi | checks | dropped | busy 409 | kết quả |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Run 1 | 50 | 50.0 | 50.0 | 4.21 | 4.89 | 6.77 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 100 | 100.0 | 100.0 | 3.73 | 4.62 | 6.90 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 200 | 200.0 | 200.0 | 3.79 | 5.96 | 8.30 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 400 | 400.0 | 400.0 | 4.31 | 8.46 | 16.69 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 800 | 800.0 | 800.0 | 14.14 | 138.46 | 215.25 | 0.00% | 100.00% | 0 | 0 | held |
| Run 1 | 1,200 | 905.0 | 905.0 | 2,203.70 | 2,574.63 | 2,796.31 | 0.00% | 100.00% | 17,701 | 0 | broke: p95 > 200 ms, dropped iterations, achieved < 95% of target |
| Run 1 | 1,600 | 897.9 | 897.9 | 2,240.77 | 2,594.43 | 2,734.87 | 0.00% | 100.00% | 42,116 | 0 | broke: p95 > 200 ms, dropped iterations, achieved < 95% of target |
| Run 2 | 50 | 50.0 | 50.0 | 6.10 | 7.32 | 8.49 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 100 | 100.0 | 100.0 | 5.38 | 6.76 | 8.42 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 200 | 200.0 | 200.0 | 5.56 | 8.77 | 10.89 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 400 | 400.0 | 400.0 | 6.13 | 10.69 | 15.18 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 800 | 800.0 | 800.0 | 11.29 | 28.85 | 50.32 | 0.00% | 100.00% | 0 | 0 | held |
| Run 2 | 1,200 | 1,151.6 | 1,151.6 | 1,126.91 | 1,442.74 | 1,631.36 | 0.00% | 100.00% | 2,903 | 0 | broke: p95 > 200 ms, dropped iterations |
| Run 2 | 1,600 | 1,141.1 | 1,141.1 | 1,766.98 | 1,919.09 | 2,028.89 | 0.00% | 100.00% | 27,534 | 0 | broke: p95 > 200 ms, dropped iterations, achieved < 95% of target |

Cả hai lần chạy race đều giữ được 800 it/s (p95 là 138.46 ms và 28.85 ms), gấp 4 lần Phase 1 Run 1 (200 it/s), gấp 2.67 lần Phase 1 Run 2 (300 it/s) và cao hơn v1 (+33.33% từ 600 it/s). Ở 200 it/s, goodput đặt và hủy thành công (`201`) đạt 11,434 đơn ở Run 1 và Run 2 hoàn tất 7,620 đơn; ở 400 it/s đạt 10,939 và 7,880 đơn (gấp 53.1x / 38.3x con số 206 của Phase 1 Run 1 và gấp 12.5x / 9.0x con số 873 của Run 2). Tại 800 it/s, nơi v1 đã hỏng hoàn toàn với chỉ 254 đơn `201`, Phase 2 giữ trọn 800.0 it/s với 5,180 đơn (Run 1, gấp 20.4x v1) và 5,491 đơn (Run 2, gấp 21.6x v1), trong khi 89.21% và 88.56% lượt thử nhận `409` kèm 4.35 và 4.67 backend PostgreSQL chờ Lock. Tại 1,200 it/s, cả hai phiên đều bão hòa 3 core CPU (279.51% và 282.68%) quanh `delete from booking` (43,876 ms và 30,802 ms). Tất cả 14 step qua kiểm tra SQL với 0 ghế trùng và 0 deadlock.

| Tại 1,200 it/s | Run 1 | Run 2 |
|---|---:|---:|
| Java CPU % | 109.00 | 116.87 |
| PostgreSQL CPU % | 170.51 | 165.81 |
| k6 CPU % | 63.12 | 61.24 |
| iowait % | 0.36 | 0.56 |
| Hikari active / pending đỉnh / acquire ms | 28.75 / 0 / 0.00 | 35.00 / 0 / 0.00 |
| Thread Tomcat bận, đỉnh | 40 | 40 |
| Tổng GC pause ms | 204 | 144 |
| Wait của PostgreSQL: CPU / Lock / LWLock / IO / khác | 2.36 / 0.79 / 0.09 / 0.03 / 0.52 | 1.65 / 0.06 / 0.65 / 0.06 / 0.59 |
| Deadlock / rollback | 0 / 54,066 | 0 / 68,967 |

<details>
<summary>Các câu SQL tốn nhất của race tại 1,200 it/s</summary>

| Run | Số lần gọi | Tổng ms | Trung bình ms | Đoạn truy vấn đã chuẩn hóa |
|---|---:|---:|---:|---|
| Run 1 | 54,300 | 43,876 | 0.808 | `delete from booking b where (b.customer_id = $1 or b.id in (select s.booking_id from booked_seat s where s.showtime_id = $2 and s.seat_id = any ($3))) and b.status = $5 and b.expires_at <= $4` |
| Run 1 | 54,300 | 10,442 | 0.192 | `select status from showtime where id = $1 for share` |
| Run 1 | 54,023 | 3,755 | 0.070 | `select s.seat_id from booked_seat s join booking b on b.id = s.booking_id where s.showtime_id = $1 and s.seat_id = any ($2) and (b.status in ($4, $5) or (b.status = $6 and b.expires_at > $3))` |
| Run 1 | 277 | 1,805 | 6.516 | `with ins_booking as ( insert into booking ... ) insert into booked_seat ... cross join unnest(cast($8 as uuid[]), cast($9 as bigint[]))` |
| Run 2 | 69,098 | 30,802 | 0.446 | `delete from booking b where (b.customer_id = $1 or b.id in (select s.booking_id from booked_seat s where s.showtime_id = $2 and s.seat_id = any ($3))) and b.status = 'PENDING' and b.expires_at <= $4` |
| Run 2 | 69,098 | 7,090 | 0.103 | `select status from showtime where id = $1 for share` |
| Run 2 | 68,678 | 3,323 | 0.048 | `select s.seat_id from booked_seat s join booking b on b.id = s.booking_id where s.showtime_id = $1 and s.seat_id = any ($2) and (b.status in ('CONFIRMED', 'REFUNDED') or (b.status = 'PENDING' and b.expires_at > $3))` |
| Run 2 | 420 | 1,477 | 3.516 | `with ins_booking as ( insert into booking ... ) insert into booked_seat ... cross join unnest(cast($8 as uuid[]), cast($9 as bigint[]))` |

</details>

<details>
<summary>Kiểm tra SQL theo từng step của race (14/14 PASS)</summary>

| Run | mục tiêu | 201 đã tạo | đã bỏ | tổng 409 | ghế đã có người lấy | pending | busy | trống lại | dòng đã đặt | trùng | kết quả |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Run 1 | 50 | 2,997 | 2,997 | 4 | 4 | 0 | 0 | 0 | 0 | 0 | PASS |
| Run 1 | 100 | 5,976 | 5,976 | 25 | 25 | 0 | 0 | 0 | 0 | 0 | PASS |
| Run 1 | 200 | 11,434 | 11,434 | 567 | 567 | 0 | 0 | 0 | 0 | 0 | PASS |
| Run 1 | 400 | 10,939 | 10,939 | 13,062 | 13,048 | 0 | 0 | 14 | 0 | 0 | PASS |
| Run 1 | 800 | 5,180 | 5,180 | 42,821 | 40,783 | 0 | 0 | 2,038 | 0 | 0 | PASS |
| Run 1 | 1,200 | 277 | 277 | 54,023 | 53,973 | 0 | 0 | 50 | 0 | 0 | PASS |
| Run 1 | 1,600 | 211 | 211 | 53,662 | 53,611 | 0 | 0 | 51 | 0 | 0 | PASS |
| Run 2 | 50 | 2,994 | 2,994 | 7 | 7 | 0 | 0 | 0 | 0 | 0 | PASS |
| Run 2 | 100 | 5,983 | 5,983 | 18 | 18 | 0 | 0 | 0 | 0 | 0 | PASS |
| Run 2 | 200 | 7,620 | 7,620 | 4,381 | 4,376 | 0 | 0 | 5 | 0 | 0 | PASS |
| Run 2 | 400 | 7,880 | 7,880 | 16,121 | 16,119 | 0 | 0 | 2 | 0 | 0 | PASS |
| Run 2 | 800 | 5,491 | 5,491 | 42,511 | 41,351 | 0 | 0 | 1,160 | 0 | 0 | PASS |
| Run 2 | 1,200 | 420 | 420 | 68,678 | 68,582 | 0 | 0 | 96 | 0 | 0 | PASS |
| Run 2 | 1,600 | 297 | 297 | 68,170 | 68,117 | 0 | 0 | 53 | 0 | 0 | PASS |

</details>

## So sánh giữa hai lần chạy Phase 2

| Scenario | Run 1 cao nhất giữ được | Run 2 cao nhất giữ được | Chênh lệch | Phần cứng tạo khác biệt |
|---|---:|---:|---:|---|
| account | 1,600 | 1,600 | 0% | Cùng chạm giới hạn `WARM_VUS = 512` của k6 tại 2,400 it/s |
| browse | 800 | 1,200 | +50% | CPU AMD EPYC 7B12 ở Run 2 giữ p95 34.20 ms tại 1,200 it/s (Run 1 vượt 9.87 ms) |
| book | 100 | 100 | 0% | Đĩa ảo Run 1 nhanh hơn (~1.8 ms/sync so với ~3.0 ms/sync), nhưng cùng đụng I/O ở 150 it/s |
| contention | 800 | 800 | 0% | Cùng giữ 800 it/s; trần bão hòa CPU ở Run 2 cao hơn (1,285.9 so với 1,027.2 it/s) |
| race | 800 | 800 | 0% | Đĩa nhanh hơn ở Run 1 cho goodput cao hơn tại 200 đến 400 it/s; CPU Run 2 cho p95 thấp hơn ở 800 it/s |

Hai phiên Kaggle chạy trên hai thế hệ CPU khác nhau (`Intel Xeon @ 2.20 GHz` ở Run 1 và `AMD EPYC 7B12` ở Run 2), tạo ra hai xu hướng đối nghịch rõ ràng trong 33 điểm tốc độ chung (31 trên 33 điểm có chênh lệch p95 trên 10%):

- Ở tải thấp (`50` đến `400` it/s) và mọi step phụ thuộc đĩa ghi WAL (`book` 50 đến 200 it/s, `race` 50 đến 400 it/s), Run 1 có p95 thấp hơn từ `10.75%` đến `57.84%` vì mỗi lần `wal_sync` ở Run 1 trung bình mất 1.72 đến 1.93 ms so với 2.74 đến 3.43 ms ở Run 2.
- Ở tải cao bị giới hạn bởi CPU (`account` 1,600 đến 3,200, `browse` 800 đến 1,600, `contention` 800 đến 1,600 và `race` 800 đến 1,600), Run 2 trên `AMD EPYC 7B12` có p95 thấp hơn Run 1 từ `20.12%` đến `87.04%` và đạt thông lượng bão hòa cao hơn ở mọi scenario đọc hoặc tranh chấp CPU.

<details>
<summary>p95 trên toàn bộ 33 step chung giữa Phase 2 Run 1 và Run 2</summary>

Chênh lệch là `abs(Run 2 - Run 1) / Run 1 * 100`, tính trên giá trị p95 hai chữ số thập phân của mỗi lần chạy.

| Scenario | Mục tiêu chung | Run 1 p95 ms | Run 2 p95 ms | Chênh lệch | Trên 10% |
|---|---:|---:|---:|---:|---|
| account | 50 | 1.50 | 1.70 | 13.33% | có |
| account | 100 | 1.09 | 1.39 | 27.52% | có |
| account | 200 | 0.79 | 1.18 | 49.37% | có |
| account | 400 | 0.76 | 1.16 | 52.63% | có |
| account | 800 | 1.33 | 1.34 | 0.75% | không |
| account | 1,600 | 10.99 | 4.15 | 62.24% | có |
| account | 2,400 | 166.46 | 102.01 | 38.72% | có |
| account | 3,200 | 211.31 | 168.80 | 20.12% | có |
| browse | 50 | 1.30 | 1.75 | 34.62% | có |
| browse | 100 | 1.10 | 1.69 | 53.64% | có |
| browse | 200 | 1.02 | 1.61 | 57.84% | có |
| browse | 400 | 1.66 | 1.76 | 6.02% | không |
| browse | 800 | 5.65 | 3.03 | 46.37% | có |
| browse | 1,200 | 209.87 | 34.20 | 83.70% | có |
| browse | 1,600 | 593.07 | 332.16 | 43.99% | có |
| book | 50 | 4.79 | 6.72 | 40.29% | có |
| book | 100 | 4.51 | 6.41 | 42.13% | có |
| book | 150 | 5.07 | 7.77 | 53.25% | có |
| book | 200 | 6.27 | 8.24 | 31.42% | có |
| contention | 50 | 3.67 | 4.57 | 24.52% | có |
| contention | 100 | 3.28 | 4.30 | 31.10% | có |
| contention | 200 | 3.14 | 4.38 | 39.49% | có |
| contention | 400 | 4.00 | 4.43 | 10.75% | có |
| contention | 800 | 28.34 | 8.46 | 70.15% | có |
| contention | 1,200 | 2,444.02 | 316.80 | 87.04% | có |
| contention | 1,600 | 2,489.80 | 1,841.34 | 26.04% | có |
| race | 50 | 4.89 | 7.32 | 49.69% | có |
| race | 100 | 4.62 | 6.76 | 46.32% | có |
| race | 200 | 5.96 | 8.77 | 47.15% | có |
| race | 400 | 8.46 | 10.69 | 26.36% | có |
| race | 800 | 138.46 | 28.85 | 79.16% | có |
| race | 1,200 | 2,574.63 | 1,442.74 | 43.96% | có |
| race | 1,600 | 2,594.43 | 1,919.09 | 26.03% | có |

</details>

## Bằng chứng PostgreSQL và Observability (Issue #44)

### Thống kê `pg_stat_wal` và `cinema.booking.db.commit` theo từng step

Bảng dưới ghi hiệu số của ba scenario có thao tác ghi (`account` và `browse` có 0 commit booking và chỉ phát sinh 2 đến 4 lần `wal_sync` nền mỗi step).

| Scenario | Tốc độ it/s | Số commit (R1 / R2) | Trung bình commit ms (R1 / R2) | `wal_sync` (R1 / R2) | Tổng `wal_sync` ms (R1 / R2) | Dung lượng WAL MB (R1 / R2) | Tỷ lệ `wal_sync` / commit (R1 / R2) |
|---|---:|---:|---:|---:|---:|---:|---:|
| book | 50 | 6,000 / 6,000 | 1.870 / 3.002 | 5,995 / 6,004 | 10,039.3 / 15,907.8 | 6.78 / 6.71 | 0.999 / 1.001 |
| book | 100 | 12,000 / 12,000 | 1.892 / 2.813 | 11,722 / 11,793 | 17,827.7 / 28,670.7 | 13.39 / 13.50 | 0.977 / 0.983 |
| book | 150 | 17,748 / 17,852 | 1.722 / 3.059 | 17,404 / 17,515 | 25,209.1 / 38,622.3 | 21.50 / 28.22 | 0.981 / 0.981 |
| book | 200 | 23,474 / 23,598 | 1.930 / 3.432 | 22,711 / 21,169 | 32,906.0 / 47,857.2 | 32.88 / 26.27 | 0.967 / 0.897 |
| contention | 50 | 10 / 10 | 2.119 / 3.106 | 1,118 / 1,103 | 2,319.8 / 3,098.3 | 2.10 / 3.12 | 111.800 / 110.300 |
| contention | 100 | 10 / 10 | 2.073 / 3.106 | 1,108 / 1,117 | 2,307.4 / 3,231.9 | 10.94 / 4.37 | 110.800 / 111.700 |
| contention | 200 | 10 / 10 | 2.071 / 3.178 | 1,140 / 1,149 | 2,395.1 / 3,390.2 | 10.07 / 14.53 | 114.000 / 114.900 |
| contention | 400 | 10 / 10 | 2.191 / 3.142 | 1,178 / 1,180 | 2,564.3 / 3,444.4 | 20.58 / 21.42 | 117.800 / 118.000 |
| contention | 800 | 10 / 10 | 3.893 / 4.303 | 1,192 / 1,189 | 3,039.4 / 3,749.2 | 43.59 / 42.64 | 119.200 / 118.900 |
| contention | 1,200 | 10 / 10 | 19.501 / 15.353 | 1,205 / 1,240 | 5,404.8 / 4,982.2 | 74.82 / 68.99 | 120.500 / 124.000 |
| contention | 1,600 | 10 / 10 | 31.946 / 18.162 | 1,253 / 1,203 | 5,410.8 / 6,129.0 | 65.91 / 82.14 | 125.300 / 120.300 |
| race | 50 | 5,994 / 5,988 | 1.917 / 3.073 | 6,036 / 6,044 | 10,401.8 / 16,418.9 | 3.93 / 4.13 | 1.007 / 1.009 |
| race | 100 | 11,952 / 11,966 | 1.760 / 2.739 | 11,943 / 11,914 | 19,032.2 / 28,969.7 | 12.93 / 8.01 | 0.999 / 0.996 |
| race | 200 | 22,868 / 15,240 | 1.702 / 2.745 | 22,867 / 15,709 | 34,771.3 / 37,689.9 | 15.86 / 13.84 | 1.000 / 1.031 |
| race | 400 | 21,878 / 15,760 | 1.849 / 2.930 | 22,570 / 16,368 | 35,871.3 / 39,637.5 | 26.00 / 31.27 | 1.032 / 1.039 |
| race | 800 | 10,360 / 10,982 | 3.831 / 3.964 | 10,777 / 11,616 | 24,100.9 / 31,925.4 | 48.49 / 49.46 | 1.040 / 1.058 |
| race | 1,200 | 554 / 840 | 16.752 / 14.266 | 1,680 / 1,962 | 8,189.3 / 10,732.9 | 71.26 / 74.27 | 3.032 / 2.336 |
| race | 1,600 | 422 / 594 | 17.086 / 14.853 | 1,685 / 1,799 | 8,057.4 / 9,563.8 | 57.99 / 72.83 | 3.993 / 3.029 |

**Đánh giá thực nghiệm `commit_delay = 100` và `commit_siblings = 3` (P4).** Đối chiếu hai lần chạy giải thích rõ tác dụng và giới hạn của group commit. Ở Run 1 có tốc độ `wal_sync` nhanh hơn (commit trung bình `1.72` đến `1.93 ms`), tỷ lệ `wal_sync / commit` trên `book` giảm nhẹ từ `0.999` (50 it/s) xuống `0.967` (200 it/s), chỉ gom được `2%` đến `3%` lượt flush đĩa trong khi `wal_sync_time` vẫn chiếm `72.6%` đến `89.5%` tổng thời gian commit. Trái lại ở Run 2 có đĩa ghi chậm hơn (commit trung bình `2.81` đến `3.43 ms`), khi đẩy tải `book` lên 200 it/s thì số phiên chờ commit tăng lên, giúp `commit_delay` gộp nhóm đạt tỷ lệ `wal_sync / commit = 0.897` (tiết kiệm **10.3%** số lần đồng bộ đĩa và kéo tỷ trọng `wal_sync_time` từ `88.3%` ở 50 it/s xuống `59.1%` ở 200 it/s). Dù vậy, ở ngưỡng chuyển giao `100 it/s`, tỷ lệ gộp nhóm ở cả hai phiên đều dưới `2.3%`, chứng minh bước tăng trần `book` từ 50 it/s lên 100 it/s đến chủ yếu từ việc gộp CTE trong P10 và P12. Ở `contention`, tỷ lệ `wal_sync / commit` vượt `110` lần vì 48,000 đến 77,000 giao dịch bị rollback mỗi phút vẫn phải ghi và flush bản ghi WAL hủy.

| Chỉ số tích lũy toàn phiên | Phase 2 Run 1 | Phase 2 Run 2 |
|---|---:|---:|
| `pg_stat_wal`: `wal_records` / `wal_fpi` / `wal_bytes` | 5,850,881 / 14,870 / 609.74 MB (581.49 MiB) | 6,413,724 / 11,753 / 647.32 MB (617.33 MiB) |
| `pg_stat_wal`: `wal_buffers_full` | 0 | 0 |
| `pg_stat_wal`: `wal_write` (`wal_write_time_ms`) | 206,349 (3,437.98 ms) | 197,797 (5,026.61 ms) |
| `pg_stat_wal`: `wal_sync` (`wal_sync_time_ms`) | 164,912 (297,985.58 ms) | 151,291 (399,258.48 ms) |
| `pg_stat_database`: commit / rollback / deadlock | 830,610 / 382,840 / 0 | 884,472 / 444,377 / 0 |
| `pg_stat_database`: `blks_hit` / `blks_read` (hit ratio) | 67,251,995 / 34 (99.99995%) | 77,121,944 / 34 (99.99996%) |
| `cinema.booking.db.commit`: tổng số lần (`TOTAL_TIME`) | 145,332 (301.55 s) | 132,904 (428.01 s) |
| `cinema.booking.db.commit`: `hold` / `abandon` / `pay` | 72,706 (150.53 s) / 40,014 (92.20 s) / 32,612 (58.82 s) | 66,492 (217.16 s) / 33,686 (111.79 s) / 32,726 (99.07 s) |

### Kết quả `EXPLAIN (ANALYZE, BUFFERS)` cho các index V12 (P2)

| Truy vấn | Index sử dụng | Thời gian thực thi (Run 1 / Run 2) | Số dòng (Run 1 / Run 2) | Buffer hit (Run 1 / Run 2) |
|---|---|---:|---:|---:|
| Q1: Liệt kê suất chiếu theo ngày (`GET /api/showtimes?date=...`) | `ix_showtime_starts_at` (V4) kèm filter `status <> 'CANCELLED'` và `Incremental Sort` | 0.082 ms / 0.088 ms | 60 / 60 | 3 / 3 |
| Q2: Quét và dọn Hold hết hạn (`showtime_id, status, expires_at`) | `ix_booking_showtime_status_expires` (V12) | 0.045 ms / 0.058 ms | 10 / 10 | 24 / 25 |
| Q3: Phân trang lịch sử booking (`ORDER BY created_at DESC, id DESC LIMIT 20`) | `ix_booking_customer_created_desc` (V12) | 0.015 ms / 0.042 ms | 1 / 20 | 4 / 22 |

Cả hai lần chạy cho kế hoạch truy vấn nhất quán. Q2 và Q3 dùng trực tiếp hai index của V12 dưới dạng `Index Scan` (trong đó Q3 trên Run 2 trả đủ trang 20 dòng chỉ trong 0.042 ms không cần `Sort`), còn Q1 trên bộ dữ liệu seed có 0 suất chiếu bị hủy nên planner chọn `ix_showtime_starts_at`, và trong lưu lượng `browse` thực tế truy vấn này được phục vụ hoàn toàn từ cache P11.

<details>
<summary>Kế hoạch EXPLAIN (ANALYZE, BUFFERS) nguyên văn trên Run 2</summary>

```text
--- Q1: Browse showtimes by date (ix_showtime_scheduled_starts_at) ---
 Incremental Sort  (cost=0.36..6.46 rows=61 width=558) (actual time=0.047..0.068 rows=60 loops=1)
   Sort Key: starts_at, id
   Presorted Key: starts_at
   Full-sort Groups: 2  Sort Method: quicksort  Average Memory: 29kB  Peak Memory: 29kB
   Buffers: shared hit=3
   ->  Index Scan using ix_showtime_starts_at on showtime  (cost=0.29..3.86 rows=61 width=558) (actual time=0.008..0.025 rows=60 loops=1)
         Index Cond: ((starts_at >= '2026-12-07 17:00:00+00'::timestamp with time zone) AND (starts_at < ('2026-12-07 17:00:00+00'::timestamp with time zone + '1 day'::interval)))
         Filter: ((status)::text <> 'CANCELLED'::text)
         Buffers: shared hit=3
 Planning:
   Buffers: shared hit=64
 Planning Time: 0.291 ms
 Execution Time: 0.088 ms

--- Q2: Booking lookup/cleanup by showtime+status+expires (ix_booking_showtime_status_expires) ---
 Index Scan using ix_booking_showtime_status_expires on booking  (cost=0.42..2.64 rows=1 width=16) (actual time=0.015..0.051 rows=10 loops=1)
   Index Cond: ((showtime_id = '7816bd81-3ac3-4fc7-8373-d750480a867a'::uuid) AND ((status)::text = 'PENDING'::text) AND (expires_at <= now()))
   Buffers: shared hit=25
 Planning:
   Buffers: shared hit=50
 Planning Time: 0.195 ms
 Execution Time: 0.058 ms

--- Q3: Customer booking history keyset pagination (ix_booking_customer_created_desc) ---
 Limit  (cost=0.41..21.30 rows=20 width=73) (actual time=0.016..0.034 rows=20 loops=1)
   Buffers: shared hit=22
   ->  Index Scan using ix_booking_customer_created_desc on booking  (cost=0.41..301.23 rows=288 width=73) (actual time=0.015..0.032 rows=20 loops=1)
         Index Cond: (customer_id = 'eaeb0581-fc27-4671-9e0d-53a07490e5bd'::uuid)
         Buffers: shared hit=22
 Planning:
   Buffers: shared hit=15
 Planning Time: 0.073 ms
 Execution Time: 0.042 ms
```

</details>

### Các chỉ số O1 Micrometer khác

| Tên metric Actuator | Số lần ghi nhận (Run 1 / Run 2) | Tổng thời gian (Run 1 / Run 2) | Giá trị lớn nhất (`MAX`) (Run 1 / Run 2) | Ý nghĩa thực tế |
|---|---:|---:|---:|---|
| `cinema.booking.operation` | 528,362 / 577,875 | 11,041.04 s / 9,445.44 s | 174.53 ms / 150.06 ms | Toàn bộ thao tác `hold`, `abandon`, `pay` theo 5 outcome |
| `cinema.booking.db.query` | 2,083,846 / 2,309,714 | 9,769.25 s / 7,794.12 s | 142.43 ms / 124.29 ms | Đo chi tiết 7 bước truy vấn SQL của quy trình đặt vé |
| `cinema.booking.lock.wait` | 455,736 / 511,463 | 2,400.59 s / 2,007.25 s | 110.05 ms / 71.20 ms | Thời gian chờ và giữ khóa `showtime_share` |
| `cinema.booking.deadlock.retries` | không khởi tạo | 0 s | 0 ms | Trả HTTP 404 vì có 0 deadlock trong cả hai phiên |
| `cinema.http.conflicts` | 383,030 / 444,971 | không áp dụng | không áp dụng | Phân loại hai lý do `seats_taken` và `customer_has_pending` |

## So sánh chi tiết với Phase 1 baseline (4d40ac3) và v1 (755156f)

### Thông lượng bền vững và goodput

| Scenario | Phase 1 giữ được (R1 / R2) | v1 giữ được | Phase 2 giữ được (R1 / R2) | Chênh lệch Phase 2 so với Phase 1 | Thay đổi nổi bật về độ trễ và goodput |
|---|---:|---:|---:|---:|---|
| account | 1,200 / 1,200 | 1,200 | 1,600 / 1,600 | +33.33% / +33.33% | Tại 1,600 it/s, p95 giảm từ 734.29 / 706.20 ms xuống 10.99 / 4.15 ms (`-98.50%` đến `-99.43%`) |
| browse | 400 / 400 | 800 | 800 / 1,200 | +100.00% / +200.00% | Tại 800 it/s, Phase 1 đều broke (p95 ~2 s), Phase 2 held ở 5.65 / 3.03 ms; Run 2 held tiếp 1,200 it/s (2,400 RPS) ở 34.20 ms |
| book | 50 / none | 75 | 100 / 100 | +100.00% / n/a | Cả hai phiên giữ ổn định 100.0 it/s (200.0 RPS) với p95 4.51 và 6.41 ms |
| contention | 200 / 400 | 600 | 800 / 800 | +300.00% / +100.00% | Xử lý ~48,000 `409` ở 800 it/s với p95 28.34 và 8.46 ms (Phase 1 Run 2 broke tại 600 it/s) |
| race | 200 / 300 | 600 | 800 / 800 | +300.00% / +166.67% | Tại 400 it/s hoàn tất 10,939 / 7,880 đơn `201` (gấp 53.1x / 38.3x Phase 1 Run 1); tại 800 it/s hoàn tất 5,180 / 5,491 đơn `201` |

### Đối chiếu độ trễ trên toàn bộ 22 điểm tốc độ chung

<details>
<summary>Bảng p95 trên 22 điểm tốc độ chung với Phase 1 baseline và 3 điểm tải cao với v1</summary>

Phần trăm chênh lệch tính theo `(Phase 2 - Mốc cũ) / Mốc cũ * 100` trên số hai chữ số thập phân (ghi `Run 1 / Run 2`). Dấu `-` nghĩa là mốc cũ không đo tốc độ đó.

| Scenario | Mục tiêu | Phase 1 (R1 / R2) ms | v1 ms | Phase 2 (R1 / R2) ms | So với Phase 1 Run 1 | So với Phase 1 Run 2 | So với v1 |
|---|---:|---:|---:|---:|---:|---:|---:|
| account | 50 | 3.18 / 2.77 | 2.79 | 1.50 / 1.70 | -52.83% / -46.54% | -45.85% / -38.63% | -46.24% / -39.07% |
| account | 100 | 2.40 / 1.97 | 2.19 | 1.09 / 1.39 | -54.58% / -42.08% | -44.67% / -29.44% | -50.23% / -36.53% |
| account | 200 | 2.03 / 1.68 | 2.00 | 0.79 / 1.18 | -61.08% / -41.87% | -52.98% / -29.76% | -60.50% / -41.00% |
| account | 400 | 2.23 / 1.95 | 2.17 | 0.76 / 1.16 | -65.92% / -47.98% | -61.03% / -40.51% | -64.98% / -46.54% |
| account | 800 | 3.56 / 3.70 | 2.68 | 1.33 / 1.34 | -62.64% / -62.36% | -64.05% / -63.78% | -50.37% / -50.00% |
| account | 1,600 | 734.29 / 706.20 | 137.82 | 10.99 / 4.15 | -98.50% / -99.43% | -98.44% / -99.41% | -92.03% / -96.99% |
| browse | 50 | 4.22 / 3.85 | 3.24 | 1.30 / 1.75 | -69.19% / -58.53% | -66.23% / -54.55% | -59.88% / -45.99% |
| browse | 100 | 4.93 / 4.62 | 2.79 | 1.10 / 1.69 | -77.69% / -65.72% | -76.19% / -63.42% | -60.57% / -39.43% |
| browse | 200 | 9.95 / 8.69 | 2.78 | 1.02 / 1.61 | -89.75% / -83.82% | -88.26% / -81.47% | -63.31% / -42.09% |
| browse | 400 | 131.54 / 128.44 | 3.44 | 1.66 / 1.76 | -98.74% / -98.66% | -98.71% / -98.63% | -51.74% / -48.84% |
| browse | 800 | 2,060.38 / 1,920.25 | 93.63 | 5.65 / 3.03 | -99.73% / -99.85% | -99.71% / -99.84% | -93.97% / -96.76% |
| browse | 1,200 | - | 1,073.38 | 209.87 / 34.20 | - | - | -80.45% / -96.81% |
| browse | 1,600 | - | 1,665.42 | 593.07 / 332.16 | - | - | -64.39% / -80.06% |
| book | 50 | 9.89 / 8.28 | 9.16 | 4.79 / 6.72 | -51.57% / -32.05% | -42.15% / -18.84% | -47.71% / -26.64% |
| book | 100 | 9.83 / - | 10.55 | 4.51 / 6.41 | -54.12% / -34.79% | - | -57.25% / -39.24% |
| contention | 50 | 13.02 / 8.19 | 15.72 | 3.67 / 4.57 | -71.81% / -64.90% | -55.19% / -44.20% | -76.65% / -70.93% |
| contention | 100 | 10.24 / 7.61 | 9.10 | 3.28 / 4.30 | -67.97% / -58.01% | -56.90% / -43.50% | -63.96% / -52.75% |
| contention | 200 | 16.63 / 9.14 | 6.99 | 3.14 / 4.38 | -81.12% / -73.66% | -65.65% / -52.08% | -55.08% / -37.34% |
| contention | 400 | 6,353.35 / 83.67 | 10.10 | 4.00 / 4.43 | -99.94% / -99.93% | -95.22% / -94.71% | -60.40% / -56.14% |
| contention | 800 | - / 5,620.68 | 2,540.86 | 28.34 / 8.46 | - | -99.50% / -99.85% | -98.88% / -99.67% |
| race | 50 | 9.91 / 7.96 | 9.90 | 4.89 / 7.32 | -50.66% / -26.14% | -38.57% / -8.04% | -50.61% / -26.06% |
| race | 100 | 10.10 / 7.77 | 11.73 | 4.62 / 6.76 | -54.26% / -33.07% | -40.54% / -13.00% | -60.61% / -42.37% |
| race | 200 | 15.52 / 10.90 | 14.33 | 5.96 / 8.77 | -61.60% / -43.49% | -45.32% / -19.54% | -58.41% / -38.80% |
| race | 400 | 8,009.27 / 1,522.60 | 22.62 | 8.46 / 10.69 | -99.89% / -99.87% | -99.44% / -99.30% | -62.60% / -52.74% |
| race | 800 | - | 3,295.35 | 138.46 / 28.85 | - | - | -95.80% / -99.12% |

</details>

### Đối chiếu tài nguyên ở đúng cùng mức tải

| Scenario và tốc độ | Mốc đối chiếu (đạt it/s) | Java CPU % | PostgreSQL CPU % | k6 CPU % | `iowait` % | Hikari active / pending đỉnh / acquire ms | Tomcat đỉnh | GC pause ms | Rollback |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| account tại 1,600 it/s | Phase 1 Run 1 / Run 2 | 129.97 / 135.06 | 41.35 / 36.83 | 58.43 / 56.28 | 0.02 / 0.02 | 1.30 / 74 / 1.03 và 1.94 / 187 / 3.52 | 70 / 200 | 393 / 380 | 0 / 0 |
| account tại 1,600 it/s | v1 (1,597.7) | 118.99 | 29.22 | 55.97 | 0.03 | 0.19 / 0 / 0.00 | 7 | 81 | 0 |
| account tại 1,600 it/s | Phase 2 Run 1 / Run 2 | 65.53 / 76.54 | 0.61 / 0.63 | 42.17 / 47.14 | 0.03 / 0.07 | 0.02 / 0 / 0.06 và 0.05 / 0 / 0.01 | 5 / 6 | 103 / 67 | 0 / 0 |
| browse tại 1,200 it/s | v1 (1,083.5) | 201.83 | 73.06 | 78.42 | 0.01 | 29.76 / 0 / 0.00 | 40 | 243 | 0 |
| browse tại 1,200 it/s | Phase 2 Run 1 / Run 2 | 165.30 / 145.59 | 19.47 / 20.25 | 66.52 / 64.88 | 0.02 / 0.02 | 0.31 / 0 / 0.00 và 0.31 / 0 / 0.00 | 18 / 6 | 187 / 137 | 0 / 0 |
| book tại 50 it/s | Phase 1 Run 2 / v1 | 34.16 / 38.28 | 13.15 / 15.97 | 9.23 / 9.57 | 6.20 / 10.66 | 0.33 / 0 / 0.16 và 0.42 / 0 / 0.01 | 5 / 4 | 29 / 16 | 1 / 1 |
| book tại 50 it/s | Phase 2 Run 1 / Run 2 | 14.72 / 18.58 | 8.22 / 10.73 | 6.52 / 8.55 | 6.50 / 10.05 | 0.21 / 0 / 0.01 và 0.30 / 0 / 0.02 | 4 / 4 | 5 / 4 | 1 / 1 |
| book tại 100 it/s | v1 (99.5) | 52.44 | 29.02 | 20.62 | 17.47 | 1.72 / 0 / 0.00 | 35 | 17 | 1 |
| book tại 100 it/s | Phase 2 Run 1 / Run 2 | 19.23 / 26.50 | 13.17 / 18.53 | 11.46 / 15.00 | 11.40 / 17.79 | 0.52 / 0 / 0.01 và 0.91 / 0 / 0.00 | 4 / 11 | 12 / 12 | 1 / 1 |
| race tại 400 it/s | Phase 1 Run 2 / v1 | 141.92 / 119.57 | 148.58 / 82.25 | 34.30 / 32.02 | 0.61 / 11.69 | 9.50 / 192 / 88.28 và 1.60 / 0 / 0.00 | 200 / 28 | 326 / 58 | 22,876 / 17,830 |
| race tại 400 it/s | Phase 2 Run 1 / Run 2 | 62.15 / 71.72 | 67.31 / 70.61 | 33.21 / 33.40 | 18.25 / 18.62 | 2.11 / 0 / 0.00 và 2.71 / 0 / 0.00 | 8 / 6 | 36 / 27 | 13,001 / 16,033 |
| contention tại 800 it/s | v1 (728.4) | 168.65 | 108.88 | 59.80 | 0.36 | 30.00 / 0 / 0.00 | 40 | 289 | 43,542 |
| contention tại 800 it/s | Phase 2 Run 1 / Run 2 | 102.41 / 99.03 | 117.11 / 98.26 | 49.55 / 44.82 | 0.60 / 0.92 | 2.19 / 0 / 0.00 và 1.87 / 0 / 0.00 | 14 / 13 | 75 / 61 | 47,825 / 47,768 |
| race tại 800 it/s | v1 (668.3) | 153.72 | 127.66 | 59.64 | 0.50 | 28.00 / 0 / 0.00 | 40 | 9 | 39,836 |
| race tại 800 it/s | Phase 2 Run 1 / Run 2 | 110.09 / 105.29 | 148.06 / 125.62 | 56.27 / 48.50 | 3.58 / 7.63 | 9.39 / 0 / 0.00 và 8.11 / 0 / 0.00 | 40 / 39 | 93 / 65 | 42,573 / 42,302 |

### Chuyển dịch điểm nghẽn và chi phí SQL

| Scenario | Điểm nghẽn ở Phase 1 (`4d40ac3`) | Thay đổi kỹ thuật ở Phase 2 (`5e5c421`) | Điểm nghẽn mới ở Phase 2 | Chuyển dịch chi phí SQL trên đường nóng |
|---|---|---|---|---|
| account | Hàng đợi 70 và 200 Tomcat thread, 74 và 187 Hikari pending; 95,591 và 95,774 lần `BEGIN READ ONLY` | Bỏ transaction read-only thừa (P5), Tomcat/Hikari 40/40, cache `AccountService.get` trên `BoundedLruCache` chia shard (P13), `JdbcClient` và tái sử dụng cache (PR #73) | Rơi 1,778 và 569 iteration ở k6 tại 2,400 it/s khi `WARM_VUS = 512`; Tomcat đỉnh chỉ 3 và 4 trên 40 | Truy vấn `account` tại 1,600 it/s giảm từ 95,591 / 95,774 lần xuống 2,464 / 2,482 lần (46 đến 51 ms), `BEGIN READ ONLY` biến mất |
| browse | k6 bão hòa 92.37% và 92.82% CPU ở 600 it/s; quét bảng `seat` (9,674 / 9,372 ms) | Bỏ parse JSON trong `browse.js` (P6), cache layout (P3), N+1 và GZIP (P9), cache danh sách `showtime` và ghế tính giá sẵn (P11) | Run 1 vượt p95 9.87 ms ở 1,200 it/s (209.87 ms); Run 2 held 1,200 it/s (34.20 ms) và chạm trần Java 182.39% tại 1,600 it/s | Truy vấn bảng `seat` và `showtime` biến mất khỏi top SQL; tại 1,200 it/s chỉ còn 72,002 lần đọc `booked_seat` (0.008 đến 0.010 ms/lần) |
| book | Chờ đĩa khi commit (`iowait` 12.43% và 6.20%) | Cache layout (P3), `Persistable<UUID>` cho 9 entity và `reWriteBatchedInserts=true` (P4, P8), `JdbcClient` CTE gộp thanh toán (P10) và gộp chèn booking (P12) | Rơi 127 / 75 iteration ở 150 it/s khi `iowait` lên 15.66% và 22.28% | Bỏ đọc bảng `seat` và đọc lại `booking`; chu kỳ 2 bước chỉ còn 2 câu CTE gộp tốn 0.186 đến 0.250 ms/lần |
| contention | Quét toàn suất chiếu mỗi lần thua (95,431 / 68,335 ms) và 189 Hikari pending | Chỉ đọc `seat_id` yêu cầu (P1), index V12 (P2), pool 40/40, `UniqueClaim.hold` qua `JdbcClient` và mảng `= any` (P12) | CPU 3 core chạm trần tại 1,200 it/s (278.85% / 269.97%), Tomcat 40/40, 61,256 / 72,004 rollback | `findOccupiedSeats` ở 800 it/s giảm từ 6.646 / 2.825 ms xuống 0.026 / 0.021 ms (`-99.61%` / `-99.08%`); hết 224,724 dòng log `HHH100503` |
| race | Quét toàn suất chiếu (149,275 / 51,148 ms), đọc bảng `seat`, 190 / 192 Hikari pending | P1, P2, P3, P8, P10, P12 và pool 40/40 | CPU 3 core bão hòa tại 1,200 it/s (279.51% / 282.68%) quanh `delete from booking` (43,876 / 30,802 ms) | Goodput `201` tại 400 it/s tăng từ 206 / 873 lên 10,939 / 7,880; các truy vấn đọc `seat` và quét toàn suất chiếu biến mất |

## Những thay đổi và cải tiến của Phase 2 so với Phase 1

So với commit `4d40ac3` của nhóm Phase 1, mã nguồn `5e5c421` thực hiện các thay đổi cụ thể ở năm mảng kỹ thuật:

| Nhóm công việc | Mã hạng mục | Cơ chế kỹ thuật đã triển khai | Tác động đo được và kiểm chứng (`n = 2`) |
|---|---|---|---|
| Hiệu năng truy vấn, driver và bộ nhớ đệm | P1 đến P13, PR #73 | Chỉ đọc `seat_id` yêu cầu (P1); tinh chỉnh index V12 (P2); cache layout phòng chiếu bất biến (P3); cài `Persistable<UUID>` cho toàn bộ 9 JPA entity và bật `reWriteBatchedInserts=true` (P4, P8); bỏ `BEGIN READ ONLY` ở `account` và cân bằng Tomcat/Hikari 40/40 (P5); bỏ parse JSON thừa trong `browse.js` (P6); phân trang keyset (P7); xóa N+1 và bật GZIP (P9); chuyển thanh toán và giữ ghế `UniqueClaim.hold` sang `JdbcClient` compound CTE kèm padding `IN` và toán tử `= any` (P10, P12, PR #73); cache `showtime` và `PricedSeat` kèm `ETag`/`Cache-Control` (P11); cài `BoundedLruCache` chia shard và cache đọc `AccountService.get` TTL 30 giây (P13). | Tăng max held `account` từ 1,200 lên 1,600 it/s cả hai phiên, `browse` từ 400 lên 800 và 1,200 it/s, `book` từ 50 lên 100 it/s, `contention` và `race` lên 800 it/s; cắt 100% log `HHH100503` (từ 224,724 dòng về 0). |
| Kiến trúc mô-đun và xử lý tranh chấp ghế | A1 đến A4, C1 đến C3 | Gom quản lý tồn kho ghế về mô-đun `SeatInventory` trong `business` (A1 đến A3); xóa chu trình phụ thuộc và giữ lớp `business` thuần JDK theo [ADR 0001](adr/0001-framework-free-business-layer.vi.md) dưới kiểm soát ArchUnit (A4); triển khai và benchmark 4 chiến lược tranh ghế `unique`, `pessimistic`, `optimistic`, `single-writer` ([ADR 0010](adr/0010-seat-contention-strategies-benchmark-comparison.vi.md), C1); thêm `AntiHoardingGuard` chống giữ ghế hàng loạt (C2); bổ sung kiểm thử deadlock đa luồng bằng Testcontainers (C3). | Toàn bộ 28 step `contention` và `race` trên hai phiên Kaggle qua kiểm tra SQL với 0 deadlock và 0 ghế trùng. |
| Bảo mật và độ tin cậy thanh toán | S1 đến S6 | Giới hạn tần suất token bucket Bucket4j cho auth, login và API kèm `Retry-After` ([ADR 0011](adr/0011-token-bucket-rate-limiting.vi.md), S1); access token ngắn hạn, `refresh_token` xoay vòng (V14) và thu hồi JWT qua `TokenBlacklist` (S2); thanh toán idempotent theo `Idempotency-Key` với bảng `payment_transaction` (V13, S3); quản lý Admin trong DB và bảng `audit_log` chỉ nối thêm ghi nguyên tử cùng giao dịch (V15, S4); chống giả mạo `X-Forwarded-For`, giới hạn cache JWT và cờ Swagger (S5); HTTP security headers CSP, HSTS, Referrer-Policy và Permissions-Policy (S6). | Đóng các lỗ hổng High/Medium ở mục Known issues của Phase 1 và vượt qua các job Gitleaks, Trivy, Newman, Schemathesis trên CI. |
| Sửa lỗi biên và chuẩn hóa hợp đồng API | B1 đến B8, D1 | Chặn tràn số `basePrice` khi tạo suất chiếu (B1); sửa điều kiện `REFUNDED` trong `findOccupiedSeats` (B2); bắt đúng tên constraint SQL trùng email (B3); đồng bộ thứ tự lỗi giữa fake in-memory và PostgreSQL (B4); tắt multipart resolver tránh 500 (B5); trả RFC 9457 `application/problem+json` tại `/error` (B6); tắt ép kiểu scalar sang String trong Jackson (B7); chặn ký tự NUL `\u0000` (B8); đồng bộ OpenAPI 3.1 trong [openapi.json](openapi.json) và xóa ký tự lỗi mã hóa (D1). | Các test hồi quy API và fuzzing Schemathesis trên CI chạy xanh không phát sinh HTTP 500. |
| Quan sát, hạ tầng và vá lỗ hổng phụ thuộc | O1 đến O4, DEP1, DEP2 | Bổ sung `BookingMetrics` đo riêng query, commit, lock wait, deadlock retry và `409` (O1); thiết kế kiến trúc đa instance và failover trong [loadtest-v1.md](loadtest-v1.md#triển-khai-đa-instance-và-failover) (O2); hạ log WARN khi mất cuộc đua ghế (O3); hạ sampling tracing xuống `0.1`, access log `WARN` và tái sử dụng meter theo tag (O4); vá CVE ở Tomcat và Jackson rồi nâng Spring Boot lên `4.1.2` kèm Dockerfile phân tầng, ghim digest và `HEALTHCHECK` (DEP1, DEP2). | Cung cấp đủ số liệu O1 trong `phase2-evidence.txt` và giữ ảnh container sạch lỗ hổng nghiêm trọng. |

## Giới hạn phương pháp đo, yếu tố gây nhiễu và bước tiếp theo

1. **Khác biệt nền tảng CPU và đĩa ảo giữa hai phiên Kaggle.** Hai phiên chạy trên hai loại CPU khác nhau (`Intel Xeon @ 2.20 GHz` ở Run 1 và `AMD EPYC 7B12` ở Run 2), nên 31 trên 33 step chung có p95 chênh lệch trên 10% (20.12% đến 87.04%). Dù vậy, bốn trên năm scenario vẫn chốt cùng một ngưỡng max held giữa hai lần chạy (`account` 1,600, `book` 100, `contention` 800, `race` 800), riêng `browse` dao động từ 800 it/s (Run 1 vượt p95 đúng 9.87 ms ở 1,200 it/s) lên 1,200 it/s (Run 2).
2. **Biến nhiễu hạ tầng và cấu hình bảo vệ.** Các chỉ số cấp SQL và cache (`account` cache hit 97.41% đến 98.30%, bỏ truy vấn `seat` và `showtime` ở `browse`, `findOccupiedSeats` giảm 99.61% đến 99.68%) chứng minh trực tiếp hiệu quả mã nguồn Phase 2. Ngược lại, thông lượng tổng của `book`, `contention` và `race` chịu tác động gộp từ nâng cấp PostgreSQL 14.24 lên 16.15, Spring Boot 4.1.2, bốn cờ JVM, pool 40/40, thay đổi trên `account.js`/`browse.js` và việc tắt bốn cờ mặc định (`RATE_LIMIT_ENABLED`, `ANTI_HOARDING_ENABLED`, `TRACING_SAMPLING_PROBABILITY`, `HTTP_ACCESS_LOG_LEVEL`). Trên cấu hình sản phẩm mặc định, rate limit API 3,000 request mỗi phút sẽ chặn tải trước khi đạt 800 đến 1,600 it/s.
3. **Giới hạn kịch bản k6 và `SLOT_OFFSET` trong notebook.** Ở `account` 2,400 it/s, giới hạn `WARM_VUS = 512` làm rơi 1,778 (Run 1) và 569 (Run 2) iteration dù Tomcat đỉnh chỉ 3 và 4 trên 40 thread. Ở `book`, pha `warmup` chạy 3,001 iteration trong khi `SLOT_OFFSET` chỉ cộng `50 * 60 = 3,000`, gây trùng đúng 1 ghế tại đầu mỗi step 50, 100 và 200 it/s trên cả hai phiên. Nên nâng `WARM_VUS` trong `account.js` và cập nhật `SLOT_OFFSET` theo số iteration thực tế nếu chạy lại để đo trần cao hơn của `account`.
4. **Giới hạn vật lý `wal_sync` ở `book` và đánh đổi goodput ở `race`.** Cả hai lần chạy `book` vẫn chạm trần I/O ghi đĩa tại 150 it/s (`wal_sync_time` chiếm 72.6% đến 89.5% thời gian commit ở Run 1 và 59.1% đến 88.3% ở Run 2). Ở `race` 800 it/s, cả hai phiên đạt `held` nhưng tỷ lệ `409` chiếm 89.21% (Run 1) và 88.56% (Run 2), làm goodput đơn `201` giảm xuống 5,180 và 5,491 so với đỉnh 10,939 và 7,880 ở 400 it/s.
5. **Kế hoạch truy vấn Q1 và phạm vi một instance.** Truy vấn Q1 trên dữ liệu seed chọn `ix_showtime_starts_at` vì chưa có suất chiếu bị hủy; toàn bộ phép đo Kaggle chỉ đại diện cho một API và một PostgreSQL trên 4 vCPU, còn kiểm thử đa instance và failover cần thực hiện trên staging nhiều máy theo [loadtest-v1.md](loadtest-v1.md#triển-khai-đa-instance-và-failover).

## Tái lập

Toàn bộ output thô của cả hai phiên (`env.txt`, `phase2-evidence.txt`, `app.log`, từng thư mục step và biểu đồ) nằm trong tab Output của notebook [duongtung1812/kiem-thu-performance-ktpm](https://www.kaggle.com/code/duongtung1812/kiem-thu-performance-ktpm). Các biểu đồ trong `docs/loadtest-phase2/` được dựng trực tiếp từ hai bộ output trên bằng lệnh:

```bash
python3 loadtest/report.py <phase2-run1-results>
python3 loadtest/report.py <phase2-run2-results>
python3 loadtest/charts.py --out docs/loadtest-phase2 \
  phase2-run1=<phase2-run1-results> \
  phase2-run2=<phase2-run2-results>
```

Nếu tải thêm hai bộ output của Phase 1 baseline, có thể vẽ chồng cả bốn lần chạy (tối đa bốn đường trên mỗi biểu đồ theo `charts.py`):

```bash
python3 loadtest/charts.py --out docs/loadtest-phase2 \
  baseline-1=<p1-run1-results> \
  baseline-2=<p1-run2-results> \
  phase2-run1=<phase2-run1-results> \
  phase2-run2=<phase2-run2-results>
```
