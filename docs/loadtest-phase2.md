# Kết quả kiểm thử hiệu năng Phase 2 trên Kaggle

Notebook Kaggle CPU [duongtung1812/kiem-thu-performance-ktpm](https://www.kaggle.com/code/duongtung1812/kiem-thu-performance-ktpm) đã chạy độc lập hai phiên tại commit `5e5c421` trên nhánh `main` của kho `Duonglt1812/se-phase-02-test` vào ngày 2026-12-07, và cả hai phiên đều hoàn thành đủ năm scenario. Output thô nằm ngoài Git; chỉ báo cáo này và sáu biểu đồ PNG vẽ chồng hai lần chạy trong `docs/loadtest-phase2/` được lưu trong kho mã nguồn. Báo cáo đối chiếu trực tiếp bộ kết quả Phase 2 (`n = 2` lần chạy) với Phase 1 baseline tại commit `4d40ac3` (`n = 2` lần chạy) trong [loadtest-baseline.vi.md](loadtest-baseline.vi.md).

## Tóm tắt

![Tóm tắt kết quả kiểm thử Phase 2: step cao nhất còn giữ được của hai lần chạy và năm scenario](loadtest-phase2/summary.png)

| Scenario | Phase 1 giữ được, it/s (R1 / R2) | Phase 2 giữ được, it/s (R1 / R2) | Tăng tuyệt đối (it/s và RPS) | Tăng % và hệ số gấp | Hỏng đầu tiên (P1 lên P2, it/s) | Tầng quá tải đầu tiên ở Phase 2 |
|---|---:|---:|---:|---:|---:|---|
| account | 1,200 / 1,200 | 1,600 / 1,600 | +400 it/s (+400 RPS) | +33.33% (1.33x) | 1,600 / 1,600 lên 2,400 / 2,400 (+800 it/s, +50.00%) | Rơi iteration ở k6 (`WARM_VUS = 512`) khi p95 còn 166.46 / 102.01 ms, Tomcat đỉnh 3 / 4 trên 40, PostgreSQL CPU 0.73% / 0.70% |
| browse | 400 / 400 | 800 / 1,200 | +400 / +800 it/s (+800 / +1,600 RPS) | +100.00% / +200.00% (2.00x / 3.00x) | 600 / 600 lên 1,200 / 1,600 (+600 / +1,000 it/s, +100.00% / +166.67%) | Run 1 vượt p95 đúng 9.87 ms ở 1,200 it/s (209.87 ms, 0 dropped); Run 2 giữ trọn 1,200 it/s (2,400 RPS, p95 34.20 ms) và chạm trần Java 182.39% tại 1,600 it/s |
| book | 50 / none | 100 / 100 | +50 it/s (+100 RPS) so với R1; từ none lên 100 it/s so với R2 | +100.00% (2.00x) so với R1 | 75 / 50 lên 150 / 150 (+75 / +100 it/s, +100.00% / +200.00%) | Rơi 127 / 75 iteration do đồng bộ đĩa ghi WAL (`iowait` 15.66% / 22.28%); p95 chỉ 5.07 / 7.77 ms |
| contention | 200 / 400 | 800 / 800 | +600 / +400 it/s (+600 / +400 RPS) | +300.00% / +100.00% (4.00x / 2.00x) | 300 / 600 lên 1,200 / 1,200 (+900 / +600 it/s, +300.00% / +100.00%) | Bão hòa CPU trên 3 core chia sẻ (278.85% / 269.97%), Tomcat 40/40 và 61,256 / 72,004 rollback tại 1,200 it/s |
| race | 200 / 300 | 800 / 800 | +600 / +500 it/s (+600 / +500 RPS) | +300.00% / +166.67% (4.00x / 2.67x) | 300 / 400 lên 1,200 / 1,200 (+900 / +800 it/s, +300.00% / +200.00%) | Bão hòa CPU trên 3 core chia sẻ (279.51% / 282.68%), Tomcat 40/40 và 54,066 / 68,967 rollback; goodput `201` ở 400 it/s đạt 10,939 / 7,880 đơn |

Bốn trên năm scenario của Phase 2 đạt cùng mức max sustainable throughput giữa hai lần chạy (`0%` chênh lệch), riêng `browse` đạt 800 it/s ở Run 1 (`Intel Xeon @ 2.20 GHz`) và 1,200 it/s ở Run 2 (`AMD EPYC 7B12`). Toàn bộ 28 step `contention` (14 step) và `race` (14 step) qua kiểm tra SQL với 0 ghế trùng và 0 deadlock. Trên cả 22 điểm tốc độ chung với Phase 1 baseline, p95 của Phase 2 ở cả Run 1 lẫn Run 2 đều thấp hơn cả hai lần chạy Phase 1, giảm từ `-8.04%` (`race` 50 it/s) tới `-99.94%` (`contention` 400 it/s, nhanh hơn 1,588.3x).

## Output nhận được ở Phase 2

Hai lần chạy ghi hai bộ output độc lập vào thư mục `results/` của Kaggle, mỗi lần chạy gồm 33 step có đo (`account` 8 step, `browse` 7 step, `book` 4 step, `contention` 7 step, `race` 7 step), 5 thư mục `warmup` và 4 thư mục `login`.

| Thành phần trong `results/` | Quy mô trên cả hai lần chạy (`Run 1` và `Run 2`) | Vai trò trong báo cáo |
|---|---|---|
| `env.txt` | 2 file (105 dòng mỗi file) ghi commit `5e5c421`, phần cứng (`Intel Xeon @ 2.20 GHz` ở Run 1, `AMD EPYC 7B12` ở Run 2), affinity CPU 0 và 1 đến 3, cờ JVM, tham số PostgreSQL 16.15 và cờ runtime | Xác minh điều kiện phần cứng khác nhau giữa hai phiên Kaggle và tính nhất quán phần mềm |
| `phase2-evidence.txt` | 2 file (308 dòng mỗi file) chứa bảng `pg_stat_wal` và `cinema.booking.db.commit` theo từng step, chỉ số Actuator O1 và 3 kế hoạch `EXPLAIN (ANALYZE, BUFFERS)` cho các index V12 | Bằng chứng trực tiếp cho Issue #44 (P2, P4 và O1) |
| `app.log` | 2 file, mỗi file có đúng 48 dòng JSON thuần lúc khởi động (`48 INFO`, `0 WARN`, `0 ERROR`); không phát sinh cảnh báo JDBC batch hay lỗi ứng dụng suốt 33 step đo | Chứng minh dịch vụ sạch lỗi và sạch cảnh báo khi tranh chấp ghế |
| `<scenario>/<rate>/summary.json` | 66 file JSON (33 mỗi lần chạy) ghi phân vị độ trễ, throughput, check, dropped và bộ đếm `409` của k6 | Đầu vào cho `report.py` và `charts.py` |
| `<scenario>/<rate>/telemetry.csv` | 66 file CSV lấy mẫu mỗi giây CPU của Java, PostgreSQL, k6, `iowait`, Hikari, Tomcat busy, GC pause và PostgreSQL wait | Xác định tầng quá tải đầu tiên ở mỗi step |
| `<scenario>/<rate>/statements.csv` | 66 file CSV ghi 20 câu SQL có tổng thời gian cao nhất từ `pg_stat_statements` | Đo dịch chuyển chi phí SQL trên đường nóng |
| `<scenario>/<rate>/database.json` | 66 file JSON ghi hiệu số `deadlocks` và `rollbacks` của PostgreSQL | Kiểm chứng 0 deadlock ở mọi mức tải |
| `<scenario>/<rate>/phase2_metrics.json` | 66 file JSON ghi hiệu số `cinema.booking.db.commit` và `pg_stat_wal` theo từng step | Đo tỷ lệ `wal_sync / commit` giữa hai loại đĩa ảo Kaggle |
| `<scenario>/<rate>/verification.txt` | 28 file (14 step mỗi lần chạy) đối chiếu HTTP `201`, abandon và `409` với bảng `booked_seat` | Chứng minh không có ghế đặt trùng ở cả hai phiên |
| `charts/*.png` | Vẽ chồng `phase2-run1` và `phase2-run2` qua `loadtest/charts.py` vào 6 file PNG trong `docs/loadtest-phase2/` | Hiển thị trực quan biên dao động giữa hai lần chạy Phase 2 |

## Môi trường và phương pháp đo

Giao thức đo giữ nguyên [ADR 0003](adr/0003-load-test-on-kaggle-without-docker.vi.md) và [ADR 0007](adr/0007-capacity-baseline-by-stepped-arrival-rate-runs.vi.md). Mỗi scenario chạy warm-up 50 it/s không đo, chạy các step 60 giây từ 50 đến tối đa 6,400 it/s theo bội số 2, rồi thử một step ở điểm giữa sau step hỏng đầu tiên. Step bị tính `broke` khi p95 vượt 200 ms, lỗi ngoài dự kiến trên 1%, check dưới 99%, có dropped iteration hoặc tốc độ đạt dưới 95% mục tiêu.

| Hạng mục | Phase 1 baseline (`4d40ac3`, n = 2) | Phase 2 Run 1 (`5e5c421`) | Phase 2 Run 2 (`5e5c421`) |
|---|---|---|---|
| Commit mã nguồn | `4d40ac3add0fa3f8d26e8a2ac8cc4ef5fa138e45` | `5e5c42160060afa3f2f0a77adfa9ad27d3bd4de7` | `5e5c42160060afa3f2f0a77adfa9ad27d3bd4de7` |
| CPU phần cứng | 4 CPU, Intel Xeon @ 2.20 GHz, 31 GiB RAM | 4 CPU, Intel Xeon @ 2.20 GHz, 31 GiB RAM (L3 55 MiB) | 4 CPU, AMD EPYC 7B12, 31 GiB RAM (L3 16 MiB, L2 1 MiB) |
| CPU affinity | CPU 0 k6; CPU 1 đến 3 app và PostgreSQL | CPU 0 k6; CPU 1 đến 3 app và PostgreSQL | CPU 0 k6; CPU 1 đến 3 app và PostgreSQL |
| Runtime và stack | OpenJDK 21.0.12.1, không JVM flag, Spring Boot 4.0.x | OpenJDK 21.0.12.1, 4 JVM flag, Spring Boot 4.1.2, Tomcat 11.0.27, Hibernate 7.4.13.Final | Giống Run 1 |
| Cơ sở dữ liệu | PostgreSQL 14.24 mặc định | PostgreSQL 16.15 tinh chỉnh WAL và buffer, thêm `reWriteBatchedInserts=true` | Giống Run 1 |
| Pool và thread | Hikari 10, Tomcat 200 | Hikari 40, Tomcat 40 | Giống Run 1 |
| Kịch bản k6 | Parse JSON ở 5 scenario; `preAllocatedVUs` tới 2,000 | `responseType: 'none'` ở `account.js` và `browse.js`; `WARM_VUS = 512` | Giống Run 1 |
| Cờ nghiệp vụ | Chưa có rate limit, anti-hoarding hay tracing | Tắt rate limit, anti-hoarding, tracing `0.0`, log `WARN` | Giống Run 1 |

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

| Đối chiếu Phase 1 và Phase 2 (account) | Phase 1 (R1 / R2) | Phase 2 (R1 / R2) | Thay đổi của Phase 2 so với Phase 1 |
|---|---:|---:|---|
| Max held (it/s) | 1,200 / 1,200 | 1,600 / 1,600 | +400 it/s (+33.33%, 1.33x) trên cả hai phiên |
| First broke (it/s) | 1,600 / 1,600 | 2,400 / 2,400 | +800 it/s (+50.00%) trên cả hai phiên |
| Peak achieved (it/s) | 1,593.2 / 1,596.2 | 3,024.7 / 3,108.8 | +1,431.5 đến +1,515.6 it/s (+89.49% đến +95.13%, 1.89x đến 1.95x) |
| p95 tại 800 it/s (ms) | 3.56 / 3.70 | 1.33 / 1.34 | Giảm 2.22 đến 2.37 ms (-62.36% đến -64.05%, nhanh hơn 2.7x đến 2.8x) |
| p95 tại 1,600 it/s (ms) | 734.29 / 706.20 | 10.99 / 4.15 | Giảm 695.21 đến 730.14 ms (-98.44% đến -99.43%, nhanh hơn 64.3x đến 176.9x) |
| p99 tại 1,600 it/s (ms) | 960.64 / 943.82 | 92.91 / 38.77 | Giảm 850.91 đến 921.87 ms (-90.16% đến -95.96%, nhanh hơn 10.2x đến 24.8x) |
| Dropped tại 1,600 it/s | 411 / 226 | 0 / 0 | Giảm 411 / 226 (-100.00%) |
| Truy vấn `account` tại 1,600 it/s | 95,591 / 95,774 lần (2,123 / 1,847 ms) | 2,464 / 2,482 lần (51 / 46 ms) | Giảm 93,127 / 93,292 lần gọi (-97.42% / -97.41%) và 2,072 / 1,801 ms DB (-97.60% / -97.51%) |

Cả hai lần chạy cùng giữ được 1,600 it/s (p95 là 10.99 ms ở Run 1 và 4.15 ms ở Run 2), tăng 400 it/s (`+33.33%`) so với mức 1,200 it/s của Phase 1. Tại mốc 1,600 it/s, nơi cả hai lần chạy Phase 1 đều hỏng với 411 và 226 dropped iteration, p95 giảm từ 734.29 / 706.20 ms xuống 10.99 / 4.15 ms (`-98.44%` đến `-99.43%`), còn cache đọc `AccountService.get` (P13, TTL 30 giây trên `BoundedLruCache` chia shard) cắt truy vấn bảng `account` xuống 2,464 lần (cache hit 97.43%) và 2,482 lần (cache hit 97.41%) đồng thời xóa sạch 95,591 và 95,774 lần `BEGIN READ ONLY`. Tại 2,400 it/s, số truy vấn DB chỉ còn đúng 2,433 lần trên cả hai phiên (cache hit 98.29% và 98.30%), p95 đạt 166.46 ms và 102.01 ms, nhưng cả hai phiên đều hỏng chỉ vì dropped iteration (1,778 và 569). Nguyên nhân nằm ở `account.js` giới hạn `WARM_VUS = 512`, làm `http_req_connecting` lên tới 141.79 ms và 115.05 ms khi k6 mở thêm kết nối TCP giữa chừng, trong khi Tomcat đỉnh mới là 3 và 4 trên 40 thread, Hikari pending bằng 0 và PostgreSQL CPU dưới 1%.

| Tại 2,400 it/s | Run 1 | Run 2 |
|---|---:|---:|
| Java CPU % | 91.63 | 106.37 |
| PostgreSQL CPU % | 0.73 | 0.70 |
| k6 CPU % | 60.06 | 62.99 |
| iowait % | 0.03 | 0.07 |
| Hikari active / pending đỉnh / acquire ms | 0.00 / 0 / 0.03 | 0.04 / 0 / 0.02 |
| Thread Tomcat bận, đỉnh | 3 | 4 |
| Tổng GC pause ms | 84 | 69 |
| Wait của PostgreSQL (CPU / Lock / LWLock / IO / khác) | 0.00 / 0.00 / 0.00 / 0.00 / 0.00 | 0.00 / 0.00 / 0.00 / 0.00 / 0.00 |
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

| Đối chiếu Phase 1 và Phase 2 (browse) | Phase 1 (R1 / R2) | Phase 2 (R1 / R2) | Thay đổi của Phase 2 so với Phase 1 |
|---|---:|---:|---|
| Max held (it/s và RPS) | 400 / 400 (800.2 / 800.1 RPS) | 800 / 1,200 (1,600.0 / 2,400.0 RPS) | +400 / +800 it/s (+800 / +1,600 RPS), tăng +100.00% / +200.00% (2.00x / 3.00x) |
| First broke (it/s) | 600 / 600 | 1,200 / 1,600 | +600 / +1,000 it/s (+100.00% / +166.67%) |
| Peak achieved (it/s) | 426.6 / 433.7 (853.2 / 867.3 RPS) | 1,548.2 / 1,597.5 (3,096.4 / 3,195.0 RPS) | +1,114.5 đến +1,170.9 it/s (+256.97% đến +274.47%, 3.57x đến 3.74x) |
| p50 tại 400 it/s (ms) | 48.88 / 38.50 | 0.64 / 1.07 | Giảm 37.43 đến 48.24 ms (-97.22% đến -98.69%, nhanh hơn 36.0x đến 76.4x) |
| p95 tại 400 it/s (ms) | 131.54 / 128.44 | 1.66 / 1.76 | Giảm 126.68 đến 129.88 ms (-98.63% đến -98.74%, nhanh hơn 73.0x đến 79.2x) |
| p95 tại 800 it/s (ms) | 2,060.38 / 1,920.25 | 5.65 / 3.03 | Giảm 1,914.60 đến 2,057.35 ms (-99.71% đến -99.85%, nhanh hơn 339.9x đến 680.0x) |
| Tốc độ đạt tại 800 it/s | 426.6 / 433.7 it/s (22,350 / 21,823 dropped) | 800.0 / 800.0 it/s (0 / 0 dropped) | +373.4 / +366.3 it/s (+87.53% / +84.46%) và giảm 100.00% dropped |
| Truy vấn bảng `seat` và `showtime` | 16,186 / 15,715 ms tại 600 it/s | 0 / 0 ms tới 1,600 it/s | Biến mất khỏi top SQL (-100.00%); chỉ còn đọc `booked_seat` 0.007 đến 0.010 ms/lần |

Browse giữ được 800 it/s (1,600.0 RPS) ở Run 1 và lên tới 1,200 it/s (2,400.0 RPS, p95 chỉ 34.20 ms) ở Run 2, tăng `+400` it/s (`+100.00%`, gấp 2.00x) và `+800` it/s (`+200.00%`, gấp 3.00x) so với mức 400 it/s ở Phase 1. Ngay tại mốc giới hạn cũ 400 it/s, p95 rơi từ 131.54 / 128.44 ms xuống 1.66 / 1.76 ms (`-98.63%` đến `-98.74%`). Tối ưu P3 và P11 (cache layout phòng chiếu, danh sách suất chiếu theo ngày, danh sách ghế đã tính giá kèm `ETag`/`Cache-Control`) xóa bỏ hoàn toàn hai truy vấn `seat` và `showtime` khỏi top SQL (vốn tốn tổng cộng 16,186 ms ở Phase 1 Run 1 và 15,715 ms ở Run 2 tại 600 it/s). Toàn bộ tải SQL của `browse` tại 1,200 it/s chỉ còn duy nhất câu đọc `booked_seat` (72,002 lần gọi tốn 607 ms ở Run 1 và 693 ms ở Run 2, tức 0.008 đến 0.010 ms mỗi lần gọi). Run 1 vượt p95 đúng 9.87 ms ở 1,200 it/s (`209.87 ms`, 0 dropped), trong khi Run 2 trên CPU AMD EPYC giữ chắc 1,200 it/s (`34.20 ms`) và chỉ hỏng ở 1,600 it/s (3,195.0 RPS) khi Java dùng 182.39% CPU và k6 dùng 81.11% CPU.

| Tại step hỏng đầu tiên | Run 1 tại 1,200 it/s | Run 2 tại 1,600 it/s |
|---|---:|---:|
| Java CPU % | 165.30 | 182.39 |
| PostgreSQL CPU % | 19.47 | 24.47 |
| k6 CPU % | 66.52 | 81.11 |
| iowait % | 0.02 | 0.01 |
| Hikari active / pending đỉnh / acquire ms | 0.31 / 0 / 0.00 | 0.60 / 0 / 0.01 |
| Thread Tomcat bận, đỉnh | 18 | 24 |
| Tổng GC pause ms | 187 | 174 |
| Wait của PostgreSQL (CPU / Lock / LWLock / IO / khác) | 0.00 / 0.00 / 0.00 / 0.00 / 0.12 | 0.00 / 0.00 / 0.00 / 0.00 / 0.12 |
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

| Đối chiếu Phase 1 và Phase 2 (book) | Phase 1 (R1 / R2) | Phase 2 (R1 / R2) | Thay đổi của Phase 2 so với Phase 1 |
|---|---:|---:|---|
| Max held (it/s và RPS) | 50 / none (100.0 RPS / hỏng ở 50) | 100 / 100 (200.0 / 200.0 RPS) | +50 it/s (+100 RPS, +100.00%, 2.00x) so với R1; chuyển từ none lên 100 it/s ở R2 |
| First broke (it/s) | 75 / 50 | 150 / 150 | +75 it/s (+100.00%) so với R1; +100 it/s (+200.00%) so với R2 |
| Peak achieved (it/s) | 98.7 / 50.0 (197.3 / 99.9 RPS) | 195.6 / 196.7 (391.2 / 393.3 RPS) | +96.9 đến +98.0 it/s (+98.18% đến +99.29%, 1.98x đến 1.99x) so với R1; +145.6 đến +146.7 it/s (+291.20% đến +293.40%, 3.91x đến 3.93x) so với R2 |
| p95 tại 50 it/s (ms) | 9.89 / 8.28 | 4.79 / 6.72 | Giảm 3.17 đến 5.10 ms (-32.05% đến -51.57%) so với R1; giảm 1.56 đến 3.49 ms (-18.84% đến -42.15%) so với R2 |
| p99 tại 50 it/s (ms) | 19.50 / 83.75 | 7.06 / 9.96 | Giảm 9.54 đến 12.44 ms (-48.92% đến -63.79%) so với R1; giảm 73.79 đến 76.69 ms (-88.11% đến -91.57%, nhanh hơn 8.4x đến 11.9x) so với R2 |
| p95 tại 100 it/s (ms) | 9.83 / không đo | 4.51 / 6.41 | Giảm 5.32 / 3.42 ms (-54.12% / -34.79%, nhanh hơn 2.2x / 1.5x) so với R1 |
| p99 tại 100 it/s (ms) | 146.84 / không đo | 68.46 / 27.16 | Giảm 78.38 / 119.68 ms (-53.38% / -81.50%, nhanh hơn 2.1x / 5.4x) so với R1 |
| Dropped tại 100 it/s | 80 / không đo | 0 / 0 | Giảm 80 (-100.00%) so với R1 |

Book giữ chắc chắn 100 it/s (200.0 RPS) trên cả hai lần chạy với p95 chỉ 4.51 ms và 6.41 ms, tăng gấp đôi so với Phase 1 Run 1 (50 it/s, `+100.00%`) và khắc phục hoàn toàn tình trạng hỏng ngay tại 50 it/s của Phase 1 Run 2 (`83.75 ms` p99 và 3 dropped xuống `9.96 ms` và 0 dropped). Hai truy vấn CTE gộp trong P10 và P12 (`with ins_booking ... insert into booked_seat` ở bước giữ ghế và `WITH updated AS ... ins_tx AS (INSERT INTO payment_transaction ...)` ở bước thanh toán) xóa bỏ truy vấn đọc bảng `seat` (vốn tốn 888 ms ở Phase 1 Run 1 và 550 ms ở Run 2) và giữ thời gian thực thi từng CTE ở mức 0.186 đến 0.250 ms/lần tại 150 it/s. Dù vậy, ở 150 it/s cả hai lần chạy đều hỏng chỉ vì dropped iteration (127 và 75) trong khi CPU chưa vượt 35% và không có hàng đợi Hikari. Tín hiệu nghẽn vẫn nằm ở I/O đồng bộ `wal_sync`, với `iowait` lên 15.66% (Run 1) và 22.28% (Run 2), còn `wal_sync_time` ở 150 it/s tốn 25,209.1 ms và 38,622.3 ms. Tương tự Phase 1, các step 50, 100 và 200 it/s đều có đúng 1 check thất bại `409 Seat already taken` (trên 6,001, 12,001 và 23,475 đến 23,600 lần check) vì pha `warmup` chạy 3,001 iteration trong khi `SLOT_OFFSET` trong `loadtest/kaggle.ipynb` chỉ cộng `50 * 60 = 3,000`.

| Tại 150 it/s | Run 1 | Run 2 |
|---|---:|---:|
| Java CPU % | 24.13 | 33.84 |
| PostgreSQL CPU % | 15.69 | 23.55 |
| k6 CPU % | 16.41 | 19.20 |
| iowait % | 15.66 | 22.28 |
| Hikari active / pending đỉnh / acquire ms | 1.38 / 0 / 0.00 | 1.20 / 0 / 0.01 |
| Thread Tomcat bận, đỉnh | 25 | 5 |
| Tổng GC pause ms | 21 | 17 |
| Wait của PostgreSQL (CPU / Lock / LWLock / IO / khác) | 0.12 / 0.00 / 0.05 / 0.52 / 0.11 | 0.09 / 0.00 / 0.18 / 0.75 / 0.09 |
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

| Đối chiếu Phase 1 và Phase 2 (contention) | Phase 1 (R1 / R2) | Phase 2 (R1 / R2) | Thay đổi của Phase 2 so với Phase 1 |
|---|---:|---:|---|
| Max held (it/s) | 200 / 400 | 800 / 800 | +600 it/s (+300.00%, 4.00x) so với R1; +400 it/s (+100.00%, 2.00x) so với R2 |
| First broke (it/s) | 300 / 600 | 1,200 / 1,200 | +900 it/s (+300.00%) so với R1; +600 it/s (+100.00%) so với R2 |
| Peak achieved (it/s) | 345.8 / 426.2 | 1,027.2 / 1,285.9 | +681.4 / +940.1 it/s (+197.05% / +271.86%, 2.97x / 3.72x) so với R1; +601.0 / +859.7 it/s (+141.01% / +201.71%, 2.41x / 3.02x) so với R2 |
| p95 tại 200 it/s (ms) | 16.63 / 9.14 | 3.14 / 4.38 | Giảm 12.25 đến 13.49 ms (-73.66% đến -81.12%) so với R1; giảm 4.76 đến 6.00 ms (-52.08% đến -65.65%) so với R2 |
| p95 tại 400 it/s (ms) | 6,353.35 / 83.67 | 4.00 / 4.43 | Giảm 6,348.92 đến 6,349.35 ms (-99.93% đến -99.94%, nhanh hơn 1,434.2x đến 1,588.3x) so với R1; giảm 79.24 đến 79.67 ms (-94.71% đến -95.22%, nhanh hơn 18.9x đến 20.9x) so với R2 |
| p95 tại 800 it/s (ms) | không đo / 5,620.68 | 28.34 / 8.46 | Giảm 5,592.34 / 5,612.22 ms (-99.50% / -99.85%, nhanh hơn 198.3x / 664.4x) so với R2 |
| Phản hồi `409` tại 800 it/s | không đo / 25,565 (22,426 dropped) | 47,992 / 47,991 (0 / 0 dropped) | +22,427 / +22,426 phản hồi (+87.73% / +87.72%, 1.88x) và giảm 100.00% dropped so với R2 |
| `findOccupiedSeats` (ms/lần) | 6.646 (300 it/s) / 2.825 (600 it/s) | 0.026 / 0.021 (800 it/s) | Giảm 99.61% đến 99.68% (nhanh hơn 255.6x đến 316.5x) so với R1; giảm 99.08% đến 99.26% (nhanh hơn 108.7x đến 134.5x) so với R2 |

Cả hai lần chạy contention cùng giữ chắc 800 it/s (p95 là 28.34 ms ở Run 1 và 8.46 ms ở Run 2), gấp 4.00x Phase 1 Run 1 (`+600 it/s`, `+300.00%` từ 200 it/s) và gấp 2.00x Phase 1 Run 2 (`+400 it/s`, `+100.00%` từ 400 it/s). Ở 400 it/s, p95 rơi từ 6,353.35 ms xuống 4.00 ms ở Run 1 (`-99.94%`, nhanh hơn 1,588.3x) và xóa 3,251 dropped iteration, kéo theo lượng `409` xử lý xong tăng từ 20,740 lên 23,991 (`+3,251`, `+15.68%`). Tại 800 it/s, tối ưu chỉ đọc `seat_id` yêu cầu bằng toán tử `= any` (P1) và index V12 (P2) kéo `findOccupiedSeats` từ 95,431 ms (`6.646 ms`/lần ở 300 it/s Run 1) và 68,335 ms (`2.825 ms`/lần ở 600 it/s Run 2) xuống còn 1,146 ms (`0.026 ms`/lần) và 921 ms (`0.021 ms`/lần), tương ứng mức giảm `-98.32%` đến `-99.03%` tổng thời gian DB dù tải cao gấp 1.88x đến 2.67x. Tại step hỏng 1,200 it/s, cả 40 thread Tomcat bận, Java và PostgreSQL dùng tổng 278.85% (Run 1) và 269.97% (Run 2) CPU trên 3 core chia sẻ, và xảy ra 61,256 / 72,004 rollback với 0 deadlock. Toàn bộ 14 step ở hai phiên đều qua kiểm tra SQL với đúng 10 dòng `booked_seat` và 0 ghế trùng.

| Tại 1,200 it/s | Run 1 | Run 2 |
|---|---:|---:|
| Java CPU % | 120.18 | 126.40 |
| PostgreSQL CPU % | 158.67 | 143.57 |
| k6 CPU % | 67.24 | 60.80 |
| iowait % | 0.29 | 0.44 |
| Hikari active / pending đỉnh / acquire ms | 29.25 / 0 / 0.00 | 13.17 / 0 / 0.00 |
| Thread Tomcat bận, đỉnh | 40 | 40 |
| Tổng GC pause ms | 190 | 109 |
| Wait của PostgreSQL (CPU / Lock / LWLock / IO / khác) | 1.64 / 0.00 / 0.18 / 0.00 / 0.73 | 1.02 / 0.00 / 0.00 / 0.00 / 0.31 |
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

| Đối chiếu Phase 1 và Phase 2 (race) | Phase 1 (R1 / R2) | Phase 2 (R1 / R2) | Thay đổi của Phase 2 so với Phase 1 |
|---|---:|---:|---|
| Max held (it/s) | 200 / 300 | 800 / 800 | +600 it/s (+300.00%, 4.00x) so với R1; +500 it/s (+166.67%, 2.67x) so với R2 |
| First broke (it/s) | 300 / 400 | 1,200 / 1,200 | +900 it/s (+300.00%) so với R1; +800 it/s (+200.00%) so với R2 |
| Peak achieved (it/s) | 324.4 / 397.2 | 905.0 / 1,151.6 | +580.6 / +827.2 it/s (+178.98% / +254.99%, 2.79x / 3.55x) so với R1; +507.8 / +754.4 it/s (+127.84% / +189.93%, 2.28x / 2.90x) so với R2 |
| p95 tại 200 it/s (ms) | 15.52 / 10.90 | 5.96 / 8.77 | Giảm 6.75 đến 9.56 ms (-43.49% đến -61.60%) so với R1; giảm 2.13 đến 4.94 ms (-19.54% đến -45.32%) so với R2 |
| p95 tại 400 it/s (ms) | 8,009.27 / 1,522.60 | 8.46 / 10.69 | Giảm 7,998.58 đến 8,000.81 ms (-99.87% đến -99.89%, nhanh hơn 749.2x đến 946.7x) so với R1; giảm 1,511.91 đến 1,514.14 ms (-99.30% đến -99.44%, nhanh hơn 142.4x đến 180.0x) so với R2 |
| Dropped tại 400 it/s | 4,540 / 167 | 0 / 0 | Giảm 4,540 / 167 (-100.00%) |
| Goodput `201` tại 400 it/s | 206 / 873 đơn | 10,939 / 7,880 đơn | +10,733 / +7,674 đơn (+5,210.19% / +3,725.24%, 53.10x / 38.25x) so với R1; +10,066 / +7,007 đơn (+1,153.04% / +802.63%, 12.53x / 9.03x) so với R2 |
| `findOccupiedSeats` tại 400 it/s | không đo / 51,148 ms (2.228 ms/lần) | 343 ms (0.026 ms) / 438 ms (0.027 ms) | Giảm 50,805 / 50,710 ms (-99.33% / -99.14%) và nhanh hơn 85.7x / 82.5x mỗi lần gọi so với R2 |

Cả hai lần chạy race đều giữ được 800 it/s (p95 là 138.46 ms và 28.85 ms), gấp 4.00x Phase 1 Run 1 (`+600 it/s`, `+300.00%` từ 200 it/s) và gấp 2.67x Phase 1 Run 2 (`+500 it/s`, `+166.67%` từ 300 it/s). Ở 200 it/s, goodput đặt và hủy thành công (`201`) đạt 11,434 đơn ở Run 1 (`+84.75%` so với 6,189 và `+30.48%` so với 8,763 ở Phase 1) còn Run 2 hoàn tất 7,620 đơn. Ở 400 it/s, nơi Phase 1 sụp hàng đợi với p95 8,009.27 và 1,522.60 ms cùng 4,540 và 167 dropped iteration, Phase 2 hạ p95 xuống 8.46 và 10.69 ms (`-99.30%` đến `-99.89%`) và đưa goodput `201` lên 10,939 và 7,880 đơn (gấp 53.10x / 38.25x Phase 1 Run 1 và 12.53x / 9.03x Phase 1 Run 2). Tại 800 it/s, cả hai phiên vẫn hoàn tất 5,180 và 5,491 đơn `201` dù 89.21% và 88.56% lượt thử nhận `409` kèm 4.35 và 4.67 backend PostgreSQL chờ Lock. Tại 1,200 it/s, cả hai phiên đều bão hòa 3 core CPU (279.51% và 282.68%) quanh `delete from booking` (43,876 ms và 30,802 ms). Tất cả 14 step qua kiểm tra SQL với 0 ghế trùng và 0 deadlock.

| Tại 1,200 it/s | Run 1 | Run 2 |
|---|---:|---:|
| Java CPU % | 109.00 | 116.87 |
| PostgreSQL CPU % | 170.51 | 165.81 |
| k6 CPU % | 63.12 | 61.24 |
| iowait % | 0.36 | 0.56 |
| Hikari active / pending đỉnh / acquire ms | 28.75 / 0 / 0.00 | 35.00 / 0 / 0.00 |
| Thread Tomcat bận, đỉnh | 40 | 40 |
| Tổng GC pause ms | 204 | 144 |
| Wait của PostgreSQL (CPU / Lock / LWLock / IO / khác) | 2.36 / 0.79 / 0.09 / 0.03 / 0.52 | 1.65 / 0.06 / 0.65 / 0.06 / 0.59 |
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

## So sánh chi tiết số liệu Phase 1 (4d40ac3) và Phase 2 (5e5c421)

### Thông lượng bền vững, ngưỡng hỏng và trần bão hòa

Bảng dưới tổng hợp toàn bộ mức tăng tuyệt đối (`+it/s`), tăng tương đối (`%`) và hệ số gấp (`x`) của hai lần chạy Phase 2 khi so trực tiếp với từng lần chạy Phase 1 baseline (`n = 2`).

| Scenario | Chỉ tiêu (it/s) | Phase 1 (R1 / R2) | Phase 2 (R1 / R2) | Hơn Phase 1 Run 1 (tuyệt đối, %, gấp) | Hơn Phase 1 Run 2 (tuyệt đối, %, gấp) |
|---|---|---:|---:|---|---|
| account | Max held | 1,200 / 1,200 | 1,600 / 1,600 | +400 / +400 (+33.33% / +33.33%, 1.33x / 1.33x) | +400 / +400 (+33.33% / +33.33%, 1.33x / 1.33x) |
| account | First broke | 1,600 / 1,600 | 2,400 / 2,400 | +800 / +800 (+50.00% / +50.00%) | +800 / +800 (+50.00% / +50.00%) |
| account | Peak achieved | 1,593.2 / 1,596.2 | 3,024.7 / 3,108.8 | +1,431.5 / +1,515.6 (+89.85% / +95.13%, 1.90x / 1.95x) | +1,428.5 / +1,512.6 (+89.49% / +94.76%, 1.89x / 1.95x) |
| browse | Max held | 400 / 400 | 800 / 1,200 | +400 / +800 (+100.00% / +200.00%, 2.00x / 3.00x) | +400 / +800 (+100.00% / +200.00%, 2.00x / 3.00x) |
| browse | First broke | 600 / 600 | 1,200 / 1,600 | +600 / +1,000 (+100.00% / +166.67%) | +600 / +1,000 (+100.00% / +166.67%) |
| browse | Peak achieved | 426.6 / 433.7 | 1,548.2 / 1,597.5 | +1,121.6 / +1,170.9 (+262.92% / +274.47%, 3.63x / 3.74x) | +1,114.5 / +1,163.8 (+256.97% / +268.34%, 3.57x / 3.68x) |
| book | Max held | 50 / none | 100 / 100 | +50 / +50 (+100.00% / +100.00%, 2.00x / 2.00x) | từ none lên 100 / 100 it/s (200.0 RPS) |
| book | First broke | 75 / 50 | 150 / 150 | +75 / +75 (+100.00% / +100.00%) | +100 / +100 (+200.00% / +200.00%) |
| book | Peak achieved | 98.7 / 50.0 | 195.6 / 196.7 | +96.9 / +98.0 (+98.18% / +99.29%, 1.98x / 1.99x) | +145.6 / +146.7 (+291.20% / +293.40%, 3.91x / 3.93x) |
| contention | Max held | 200 / 400 | 800 / 800 | +600 / +600 (+300.00% / +300.00%, 4.00x / 4.00x) | +400 / +400 (+100.00% / +100.00%, 2.00x / 2.00x) |
| contention | First broke | 300 / 600 | 1,200 / 1,200 | +900 / +900 (+300.00% / +300.00%) | +600 / +600 (+100.00% / +100.00%) |
| contention | Peak achieved | 345.8 / 426.2 | 1,027.2 / 1,285.9 | +681.4 / +940.1 (+197.05% / +271.86%, 2.97x / 3.72x) | +601.0 / +859.7 (+141.01% / +201.71%, 2.41x / 3.02x) |
| race | Max held | 200 / 300 | 800 / 800 | +600 / +600 (+300.00% / +300.00%, 4.00x / 4.00x) | +500 / +500 (+166.67% / +166.67%, 2.67x / 2.67x) |
| race | First broke | 300 / 400 | 1,200 / 1,200 | +900 / +900 (+300.00% / +300.00%) | +800 / +800 (+200.00% / +200.00%) |
| race | Peak achieved | 324.4 / 397.2 | 905.0 / 1,151.6 | +580.6 / +827.2 (+178.98% / +254.99%, 2.79x / 3.55x) | +507.8 / +754.4 (+127.84% / +189.93%, 2.28x / 2.90x) |

### Độ trễ p50, p95, p99 và dropped iteration tại 8 mốc tải quyết định

Tại tám mốc tốc độ nơi Phase 1 chạm ngưỡng hoặc sụp hàng đợi, Phase 2 hạ p95 và p99 hàng chục đến hơn một nghìn lần và triệt tiêu toàn bộ dropped iteration.

| Scenario và tốc độ | Chỉ số | Phase 1 (R1 / R2) | Phase 2 (R1 / R2) | Giảm so với P1 Run 1 (tuyệt đối, %, gấp) | Giảm so với P1 Run 2 (tuyệt đối, %, gấp) |
|---|---|---:|---:|---|---|
| account tại 1,600 it/s | p50 ms | 1.65 / 1.53 | 0.52 / 0.64 | -1.13 / -1.01 ms (-68.48% / -61.21%, 3.2x / 2.6x) | -1.01 / -0.89 ms (-66.01% / -58.17%, 2.9x / 2.4x) |
| account tại 1,600 it/s | p95 ms | 734.29 / 706.20 | 10.99 / 4.15 | -723.30 / -730.14 ms (-98.50% / -99.43%, 66.8x / 176.9x) | -695.21 / -702.05 ms (-98.44% / -99.41%, 64.3x / 170.2x) |
| account tại 1,600 it/s | p99 ms | 960.64 / 943.82 | 92.91 / 38.77 | -867.73 / -921.87 ms (-90.33% / -95.96%, 10.3x / 24.8x) | -850.91 / -905.05 ms (-90.16% / -95.89%, 10.2x / 24.3x) |
| account tại 1,600 it/s | dropped | 411 / 226 | 0 / 0 | -411 (-100.00%) | -226 (-100.00%) |
| browse tại 400 it/s | p50 ms | 48.88 / 38.50 | 0.64 / 1.07 | -48.24 / -47.81 ms (-98.69% / -97.81%, 76.4x / 45.7x) | -37.86 / -37.43 ms (-98.34% / -97.22%, 60.2x / 36.0x) |
| browse tại 400 it/s | p95 ms | 131.54 / 128.44 | 1.66 / 1.76 | -129.88 / -129.78 ms (-98.74% / -98.66%, 79.2x / 74.7x) | -126.78 / -126.68 ms (-98.71% / -98.63%, 77.4x / 73.0x) |
| browse tại 400 it/s | p99 ms | 179.77 / 186.93 | 4.51 / 3.72 | -175.26 / -176.05 ms (-97.49% / -97.93%, 39.9x / 48.3x) | -182.42 / -183.21 ms (-97.59% / -98.01%, 41.4x / 50.2x) |
| browse tại 800 it/s | p50 ms | 1,273.35 / 1,167.05 | 0.70 / 0.93 | -1,272.65 / -1,272.42 ms (-99.95% / -99.93%, 1,819.1x / 1,369.2x) | -1,166.35 / -1,166.12 ms (-99.94% / -99.92%, 1,667.2x / 1,254.9x) |
| browse tại 800 it/s | p95 ms | 2,060.38 / 1,920.25 | 5.65 / 3.03 | -2,054.73 / -2,057.35 ms (-99.73% / -99.85%, 364.7x / 680.0x) | -1,914.60 / -1,917.22 ms (-99.71% / -99.84%, 339.9x / 633.7x) |
| browse tại 800 it/s | p99 ms | 2,215.26 / 2,098.56 | 44.05 / 14.71 | -2,171.21 / -2,200.55 ms (-98.01% / -99.34%, 50.3x / 150.6x) | -2,054.51 / -2,083.85 ms (-97.90% / -99.30%, 47.6x / 142.7x) |
| browse tại 800 it/s | dropped | 22,350 / 21,823 | 0 / 0 | -22,350 (-100.00%) | -21,823 (-100.00%) |
| book tại 50 it/s | p50 ms | 7.50 / 5.76 | 3.49 / 5.31 | -4.01 / -2.19 ms (-53.47% / -29.20%, 2.1x / 1.4x) | -2.27 / -0.45 ms (-39.41% / -7.81%, 1.7x / 1.1x) |
| book tại 50 it/s | p95 ms | 9.89 / 8.28 | 4.79 / 6.72 | -5.10 / -3.17 ms (-51.57% / -32.05%, 2.1x / 1.5x) | -3.49 / -1.56 ms (-42.15% / -18.84%, 1.7x / 1.2x) |
| book tại 50 it/s | p99 ms | 19.50 / 83.75 | 7.06 / 9.96 | -12.44 / -9.54 ms (-63.79% / -48.92%, 2.8x / 2.0x) | -76.69 / -73.79 ms (-91.57% / -88.11%, 11.9x / 8.4x) |
| book tại 50 it/s | dropped | 0 / 3 | 0 / 0 | 0 | -3 (-100.00%) |
| book tại 100 it/s | p50 ms | 6.83 / không đo | 3.01 / 4.80 | -3.82 / -2.03 ms (-55.93% / -29.72%, 2.3x / 1.4x) | không đo ở R2 |
| book tại 100 it/s | p95 ms | 9.83 / không đo | 4.51 / 6.41 | -5.32 / -3.42 ms (-54.12% / -34.79%, 2.2x / 1.5x) | không đo ở R2 |
| book tại 100 it/s | p99 ms | 146.84 / không đo | 68.46 / 27.16 | -78.38 / -119.68 ms (-53.38% / -81.50%, 2.1x / 5.4x) | không đo ở R2 |
| book tại 100 it/s | dropped | 80 / không đo | 0 / 0 | -80 (-100.00%) | không đo ở R2 |
| contention tại 400 it/s | p50 ms | 3,065.84 / 13.65 | 2.24 / 2.99 | -3,063.60 / -3,062.85 ms (-99.93% / -99.90%, 1,368.7x / 1,025.4x) | -11.41 / -10.66 ms (-83.59% / -78.10%, 6.1x / 4.6x) |
| contention tại 400 it/s | p95 ms | 6,353.35 / 83.67 | 4.00 / 4.43 | -6,349.35 / -6,348.92 ms (-99.94% / -99.93%, 1,588.3x / 1,434.2x) | -79.67 / -79.24 ms (-95.22% / -94.71%, 20.9x / 18.9x) |
| contention tại 400 it/s | p99 ms | 6,888.33 / 167.65 | 8.39 / 7.12 | -6,879.94 / -6,881.21 ms (-99.88% / -99.90%, 821.0x / 967.5x) | -159.26 / -160.53 ms (-95.00% / -95.75%, 20.0x / 23.5x) |
| contention tại 400 it/s | dropped | 3,251 / 0 | 0 / 0 | -3,251 (-100.00%) | 0 |
| contention tại 800 it/s | p50 ms | không đo / 4,854.08 | 3.28 / 2.99 | không đo ở R1 | -4,850.80 / -4,851.09 ms (-99.93% / -99.94%, 1,479.9x / 1,623.4x) |
| contention tại 800 it/s | p95 ms | không đo / 5,620.68 | 28.34 / 8.46 | không đo ở R1 | -5,592.34 / -5,612.22 ms (-99.50% / -99.85%, 198.3x / 664.4x) |
| contention tại 800 it/s | p99 ms | không đo / 5,961.10 | 78.11 / 17.81 | không đo ở R1 | -5,882.99 / -5,943.29 ms (-98.69% / -99.70%, 76.3x / 334.7x) |
| contention tại 800 it/s | dropped | không đo / 22,426 | 0 / 0 | không đo ở R1 | -22,426 (-100.00%) |
| race tại 400 it/s | p50 ms | 4,225.76 / 739.05 | 4.31 / 6.13 | -4,221.45 / -4,219.63 ms (-99.90% / -99.85%, 980.5x / 689.4x) | -734.74 / -732.92 ms (-99.42% / -99.17%, 171.5x / 120.6x) |
| race tại 400 it/s | p95 ms | 8,009.27 / 1,522.60 | 8.46 / 10.69 | -8,000.81 / -7,998.58 ms (-99.89% / -99.87%, 946.7x / 749.2x) | -1,514.14 / -1,511.91 ms (-99.44% / -99.30%, 180.0x / 142.4x) |
| race tại 400 it/s | p99 ms | 8,770.90 / 1,857.84 | 16.69 / 15.18 | -8,754.21 / -8,755.72 ms (-99.81% / -99.83%, 525.5x / 577.8x) | -1,841.15 / -1,842.66 ms (-99.10% / -99.18%, 111.3x / 122.4x) |
| race tại 400 it/s | dropped | 4,540 / 167 | 0 / 0 | -4,540 (-100.00%) | -167 (-100.00%) |

### Toàn bộ 22 điểm tốc độ chung (p95)

<details>
<summary>Bảng p95 trên toàn bộ 22 điểm tốc độ chung giữa Phase 1 và Phase 2 (kèm chênh lệch ms và %)</summary>

Chênh lệch tuyệt đối là `Phase 2 - Phase 1` (ms), phần trăm chênh lệch là `(Phase 2 - Phase 1) / Phase 1 * 100` tính trên số hai chữ số thập phân (ghi `P2 R1 / P2 R2`). Dấu `-` đứng một mình nghĩa là Phase 1 không đo tốc độ đó.

| Scenario | Mục tiêu | Phase 1 (R1 / R2) ms | Phase 2 (R1 / R2) ms | So với Phase 1 Run 1 (P2 R1 / P2 R2) | So với Phase 1 Run 2 (P2 R1 / P2 R2) |
|---|---:|---:|---:|---:|---:|
| account | 50 | 3.18 / 2.77 | 1.50 / 1.70 | -1.68 / -1.48 ms (-52.83% / -46.54%) | -1.27 / -1.07 ms (-45.85% / -38.63%) |
| account | 100 | 2.40 / 1.97 | 1.09 / 1.39 | -1.31 / -1.01 ms (-54.58% / -42.08%) | -0.88 / -0.58 ms (-44.67% / -29.44%) |
| account | 200 | 2.03 / 1.68 | 0.79 / 1.18 | -1.24 / -0.85 ms (-61.08% / -41.87%) | -0.89 / -0.50 ms (-52.98% / -29.76%) |
| account | 400 | 2.23 / 1.95 | 0.76 / 1.16 | -1.47 / -1.07 ms (-65.92% / -47.98%) | -1.19 / -0.79 ms (-61.03% / -40.51%) |
| account | 800 | 3.56 / 3.70 | 1.33 / 1.34 | -2.23 / -2.22 ms (-62.64% / -62.36%) | -2.37 / -2.36 ms (-64.05% / -63.78%) |
| account | 1,600 | 734.29 / 706.20 | 10.99 / 4.15 | -723.30 / -730.14 ms (-98.50% / -99.43%) | -695.21 / -702.05 ms (-98.44% / -99.41%) |
| browse | 50 | 4.22 / 3.85 | 1.30 / 1.75 | -2.92 / -2.47 ms (-69.19% / -58.53%) | -2.55 / -2.10 ms (-66.23% / -54.55%) |
| browse | 100 | 4.93 / 4.62 | 1.10 / 1.69 | -3.83 / -3.24 ms (-77.69% / -65.72%) | -3.52 / -2.93 ms (-76.19% / -63.42%) |
| browse | 200 | 9.95 / 8.69 | 1.02 / 1.61 | -8.93 / -8.34 ms (-89.75% / -83.82%) | -7.67 / -7.08 ms (-88.26% / -81.47%) |
| browse | 400 | 131.54 / 128.44 | 1.66 / 1.76 | -129.88 / -129.78 ms (-98.74% / -98.66%) | -126.78 / -126.68 ms (-98.71% / -98.63%) |
| browse | 800 | 2,060.38 / 1,920.25 | 5.65 / 3.03 | -2,054.73 / -2,057.35 ms (-99.73% / -99.85%) | -1,914.60 / -1,917.22 ms (-99.71% / -99.84%) |
| book | 50 | 9.89 / 8.28 | 4.79 / 6.72 | -5.10 / -3.17 ms (-51.57% / -32.05%) | -3.49 / -1.56 ms (-42.15% / -18.84%) |
| book | 100 | 9.83 / - | 4.51 / 6.41 | -5.32 / -3.42 ms (-54.12% / -34.79%) | - |
| contention | 50 | 13.02 / 8.19 | 3.67 / 4.57 | -9.35 / -8.45 ms (-71.81% / -64.90%) | -4.52 / -3.62 ms (-55.19% / -44.20%) |
| contention | 100 | 10.24 / 7.61 | 3.28 / 4.30 | -6.96 / -5.94 ms (-67.97% / -58.01%) | -4.33 / -3.31 ms (-56.90% / -43.50%) |
| contention | 200 | 16.63 / 9.14 | 3.14 / 4.38 | -13.49 / -12.25 ms (-81.12% / -73.66%) | -6.00 / -4.76 ms (-65.65% / -52.08%) |
| contention | 400 | 6,353.35 / 83.67 | 4.00 / 4.43 | -6,349.35 / -6,348.92 ms (-99.94% / -99.93%) | -79.67 / -79.24 ms (-95.22% / -94.71%) |
| contention | 800 | - / 5,620.68 | 28.34 / 8.46 | - | -5,592.34 / -5,612.22 ms (-99.50% / -99.85%) |
| race | 50 | 9.91 / 7.96 | 4.89 / 7.32 | -5.02 / -2.59 ms (-50.66% / -26.14%) | -3.07 / -0.64 ms (-38.57% / -8.04%) |
| race | 100 | 10.10 / 7.77 | 4.62 / 6.76 | -5.48 / -3.34 ms (-54.26% / -33.07%) | -3.15 / -1.01 ms (-40.54% / -13.00%) |
| race | 200 | 15.52 / 10.90 | 5.96 / 8.77 | -9.56 / -6.75 ms (-61.60% / -43.49%) | -4.94 / -2.13 ms (-45.32% / -19.54%) |
| race | 400 | 8,009.27 / 1,522.60 | 8.46 / 10.69 | -8,000.81 / -7,998.58 ms (-99.89% / -99.87%) | -1,514.14 / -1,511.91 ms (-99.44% / -99.30%) |

</details>

### Goodput đặt vé (201) và năng lực xử lý xung đột (409)

Dưới đây là số liệu đối chiếu từ bảng SQL verification trên toàn bộ các mức tải chung của `contention` và `race`.

| Scenario và tốc độ | Chỉ tiêu | Phase 1 (R1 / R2) | Phase 2 (R1 / R2) | So với Phase 1 Run 1 | So với Phase 1 Run 2 |
|---|---|---:|---:|---|---|
| contention tại 400 it/s | Tổng `409` xử lý | 20,740 / 23,991 | 23,991 / 23,991 | +3,251 / +3,251 (+15.68% / +15.68%, 1.16x) | +0 / +0 (0.00%, 1.00x) |
| contention tại 800 it/s | Tổng `409` xử lý | không đo / 25,565 | 47,992 / 47,991 | không đo ở R1 | +22,427 / +22,426 (+87.73% / +87.72%, 1.88x) |
| race tại 50 it/s | Đơn `201` (abandoned) | 2,996 / 2,999 | 2,997 / 2,994 | +1 / -2 (+0.03% / -0.07%, 1.00x) | -2 / -5 (-0.07% / -0.17%, 1.00x) |
| race tại 100 it/s | Đơn `201` (abandoned) | 5,946 / 5,979 | 5,976 / 5,983 | +30 / +37 (+0.50% / +0.62%, 1.01x) | -3 / +4 (-0.05% / +0.07%, 1.00x) |
| race tại 200 it/s | Đơn `201` (abandoned) | 6,189 / 8,763 | 11,434 / 7,620 | +5,245 / +1,431 (+84.75% / +23.12%, 1.85x / 1.23x) | +2,671 / -1,143 (+30.48% / -13.04%, 1.30x / 0.87x) |
| race tại 400 it/s | Đơn `201` (abandoned) | 206 / 873 | 10,939 / 7,880 | +10,733 / +7,674 (+5,210.19% / +3,725.24%, 53.10x / 38.25x) | +10,066 / +7,007 (+1,153.04% / +802.63%, 12.53x / 9.03x) |

Ở `race` 200 it/s, Phase 2 Run 1 đạt 11,434 đơn `201` (tăng 84.75% so với Phase 1 Run 1 và 30.48% so với Phase 1 Run 2), còn Phase 2 Run 2 đạt 7,620 đơn (`-1,143` đơn hay `-13.04%` so với mức 8,763 của Phase 1 Run 2). Nguyên nhân nằm ở độ trễ `wal_sync` trung bình trên đĩa ảo của phiên Run 2 (khoảng 2.75 ms mỗi lần ghi so với 1.70 ms ở Run 1), khiến mỗi giao dịch giữ ghế xong nằm chờ lâu hơn trước khi bước abandon kịp nhả ghế, qua đó tăng tỷ lệ xung đột `409` từ 3,238 lên 4,381 trên tập 10 ghế. Khi nâng lên 400 it/s, nơi cả hai lần chạy Phase 1 bị tắc nghẽn và chỉ hoàn tất được 206 và 873 đơn, Phase 2 xử lý lần lượt 10,939 và 7,880 đơn (tăng gấp 53.10x / 38.25x so với Phase 1 Run 1 và 12.53x / 9.03x so với Phase 1 Run 2).

### Tài nguyên hệ thống (CPU, Hikari, Tomcat, GC)

Trong hai bảng dưới đây, ký hiệu `đ%` biểu thị chênh lệch tuyệt đối theo điểm phần trăm (percentage points), còn ký hiệu `%` trong ngoặc là tỷ lệ thay đổi tương đối `(Phase 2 - Phase 1) / Phase 1 * 100`.

#### Bảng A. Đối chiếu ở đúng cùng mức tải mục tiêu

| Scenario và tốc độ | Chỉ số tài nguyên | Phase 1 | Phase 2 (R1 / R2) | Chênh lệch tuyệt đối và % |
|---|---|---:|---:|---|
| account tại 1,600 it/s (vs P1 Run 1) | Java CPU % | 129.97 | 65.53 / 76.54 | -64.44 / -53.43 đ% (-49.58% / -41.11%) |
| account tại 1,600 it/s (vs P1 Run 1) | PostgreSQL CPU % | 41.35 | 0.61 / 0.63 | -40.74 / -40.72 đ% (-98.51% / -98.47%) |
| account tại 1,600 it/s (vs P1 Run 1) | k6 CPU % | 58.43 | 42.17 / 47.14 | -16.26 / -11.29 đ% (-27.83% / -19.33%) |
| account tại 1,600 it/s (vs P1 Run 1) | Hikari pending đỉnh / acquire ms | 74 / 1.03 | 0 / 0.06 và 0 / 0.01 | -74 (-100.00%) / -0.97 đến -1.02 ms (-94.29% đến -99.16%) |
| account tại 1,600 it/s (vs P1 Run 1) | Tomcat đỉnh / GC pause ms | 70 / 393 | 5 / 103 và 6 / 67 | -65 / -64 (-92.86% / -91.43%) / -290 / -326 ms (-73.79% / -82.95%) |
| account tại 1,600 it/s (vs P1 Run 2) | Java CPU % | 135.06 | 65.53 / 76.54 | -69.53 / -58.52 đ% (-51.48% / -43.33%) |
| account tại 1,600 it/s (vs P1 Run 2) | PostgreSQL CPU % | 36.83 | 0.61 / 0.63 | -36.22 / -36.20 đ% (-98.33% / -98.28%) |
| account tại 1,600 it/s (vs P1 Run 2) | Hikari pending đỉnh / acquire ms | 187 / 3.52 | 0 / 0.06 và 0 / 0.01 | -187 (-100.00%) / -3.46 đến -3.51 ms (-98.33% đến -99.75%) |
| account tại 1,600 it/s (vs P1 Run 2) | Tomcat đỉnh / GC pause ms | 200 / 380 | 5 / 103 và 6 / 67 | -195 / -194 (-97.50% / -97.00%) / -277 / -313 ms (-72.89% / -82.37%) |
| book tại 50 it/s (vs P1 Run 2) | Java CPU % | 34.16 | 14.72 / 18.58 | -19.44 / -15.58 đ% (-56.90% / -45.61%) |
| book tại 50 it/s (vs P1 Run 2) | PostgreSQL CPU % | 13.15 | 8.22 / 10.73 | -4.93 / -2.42 đ% (-37.48% / -18.42%) |
| book tại 50 it/s (vs P1 Run 2) | iowait % | 6.20 | 6.50 / 10.05 | +0.30 / +3.85 đ% (thêm ghi `payment_transaction` S3 và đĩa Run 2 chậm hơn) |
| book tại 50 it/s (vs P1 Run 2) | Acquire ms / GC pause ms | 0.16 / 29 | 0.01 / 5 và 0.02 / 4 | -0.15 / -0.14 ms (-94.03% / -90.26%) / -24 / -25 ms (-82.76% / -86.21%) |
| race tại 400 it/s (vs P1 Run 2) | Java CPU % | 141.92 | 62.15 / 71.72 | -79.77 / -70.20 đ% (-56.21% / -49.46%) |
| race tại 400 it/s (vs P1 Run 2) | PostgreSQL CPU % | 148.58 | 67.31 / 70.61 | -81.27 / -77.97 đ% (-54.70% / -52.48%) |
| race tại 400 it/s (vs P1 Run 2) | Hikari pending đỉnh / acquire ms | 192 / 88.28 | 0 / 0.00 | -192 (-100.00%) / -88.28 ms (-100.00%) |
| race tại 400 it/s (vs P1 Run 2) | Tomcat đỉnh / GC pause ms | 200 / 326 | 8 / 36 và 6 / 27 | -192 / -194 (-96.00% / -97.00%) / -290 / -299 ms (-88.96% / -91.72%) |
| race tại 400 it/s (vs P1 Run 2) | Rollback / iowait % | 22,876 / 0.61 | 13,001 / 18.25 và 16,033 / 18.62 | Giảm 9,875 / 6,843 rollback (-43.17% / -29.91%); iowait +17.64 / +18.01 đ% do 10,939 / 7,880 đơn `201` ghi WAL thực |

#### Bảng B. Phase 2 chịu tải cao hơn vẫn tiêu thụ ít tài nguyên hơn

Vì Phase 1 hỏng ở `browse 600` và `contention 300 / 600` trong khi Phase 2 giữ ổn định đến `browse 800 / 1,200` và `contention 800`, bảng dưới so sánh step tải cao của Phase 2 với step hỏng của Phase 1.

| Mốc đối chiếu | Chỉ số tài nguyên | Phase 1 | Phase 2 (R1 / R2) | Chênh lệch của Phase 2 dù tải cao hơn |
|---|---|---:|---:|---|
| browse Phase 2 tại 800 it/s so với Phase 1 Run 1 / Run 2 tại 600 it/s | Tốc độ thực đạt (it/s) | 419.5 / 430.3 | 800.0 / 800.0 | +380.5 (+90.70%) so với R1; +369.7 (+85.92%) so với R2 |
| browse Phase 2 tại 800 it/s so với Phase 1 Run 1 / Run 2 tại 600 it/s | Java CPU % | 136.83 / 135.07 | 90.74 / 109.33 | -46.09 / -27.50 đ% (-33.68% / -20.10%) so với R1; -44.33 / -25.74 đ% (-32.82% / -19.06%) so với R2 |
| browse Phase 2 tại 800 it/s so với Phase 1 Run 1 / Run 2 tại 600 it/s | PostgreSQL CPU % | 64.12 / 63.41 | 11.46 / 14.89 | -52.66 / -49.23 đ% (-82.13% / -76.78%) so với R1; -51.95 / -48.52 đ% (-81.93% / -76.52%) so với R2 |
| browse Phase 2 tại 800 it/s so với Phase 1 Run 1 / Run 2 tại 600 it/s | k6 CPU % | 92.37 / 92.82 | 43.84 / 49.98 | -48.53 / -42.39 đ% (-52.54% / -45.89%) so với R1; -48.98 / -42.84 đ% (-52.77% / -46.15%) so với R2 |
| browse Phase 2 tại 800 it/s so với Phase 1 Run 1 / Run 2 tại 600 it/s | Hikari pending / Tomcat đỉnh / GC ms | 31 / 43 / 345 và 36 / 46 / 296 | 0 / 4 / 95 và 0 / 5 / 85 | -100.00% pending; Tomcat giảm 88.37% đến 91.30%; GC giảm 67.91% đến 75.36% |
| contention Phase 2 tại 400 it/s so với Phase 1 Run 1 tại 300 it/s | Tốc độ thực đạt (it/s) | 300.0 | 400.0 / 400.0 | +100.0 (+33.33%) |
| contention Phase 2 tại 400 it/s so với Phase 1 Run 1 tại 300 it/s | Java CPU % / PostgreSQL CPU % | 105.63 / 142.53 | 42.96 / 44.87 và 60.85 / 50.97 | Java giảm 62.67 / 44.78 đ% (-59.33% / -42.39%); PG giảm 97.66 / 91.56 đ% (-68.52% / -64.24%) |
| contention Phase 2 tại 400 it/s so với Phase 1 Run 1 tại 300 it/s | Hikari pending / Tomcat đỉnh / GC ms | 189 / 200 / 174 | 0 / 5 / 32 và 0 / 5 / 30 | -100.00% pending; Tomcat -195 (-97.50%); GC -142 / -144 ms (-81.61% / -82.76%) |
| contention Phase 2 tại 800 it/s so với Phase 1 Run 2 tại 600 it/s | Tốc độ thực đạt (it/s) | 425.4 | 800.0 / 800.0 | +374.6 (+88.06%) |
| contention Phase 2 tại 800 it/s so với Phase 1 Run 2 tại 600 it/s | Java CPU % / PostgreSQL CPU % | 140.87 / 126.72 | 102.41 / 117.11 và 99.03 / 98.26 | Java giảm 38.46 / 41.84 đ% (-27.30% / -29.70%); PG giảm 9.61 / 28.46 đ% (-7.58% / -22.46%) |
| contention Phase 2 tại 800 it/s so với Phase 1 Run 2 tại 600 it/s | Hikari pending / acquire ms / Tomcat đỉnh / GC ms | 189 / 97.07 / 200 / 414 | 0 / 0.00 / 14 / 75 và 0 / 0.00 / 13 / 61 | -100.00% pending và acquire; Tomcat -93.00% / -93.50%; GC -81.88% / -85.27% |

### Chi phí truy vấn SQL trên đường nóng và chuyển dịch điểm nghẽn

| Scenario | Chi phí SQL chính ở Phase 1 (`4d40ac3`) | Chi phí SQL tương ứng ở Phase 2 (`5e5c421`) | Thay đổi đo được và điểm nghẽn mới ở Phase 2 |
|---|---|---|---|
| account | Tại 1,600 it/s có 95,591 / 95,774 lần đọc `account` (2,123 / 1,847 ms) và 95,591 / 95,774 lần `BEGIN READ ONLY` (723 / 617 ms); 70 / 200 Tomcat thread và 74 / 187 Hikari pending | Tại 1,600 it/s còn 2,464 / 2,482 lần đọc `account` (51 / 46 ms); 0 lần `BEGIN READ ONLY` | Giảm 97.42% / 97.41% số lần gọi đọc `account`, giảm 97.60% / 97.51% tổng ms DB và xóa 100% `BEGIN READ ONLY`; điểm nghẽn chuyển sang giới hạn `WARM_VUS = 512` của `account.js` tại 2,400 it/s |
| browse | Tại 600 it/s có 25,168 / 25,818 lần đọc `seat` (9,674 / 9,372 ms) và đọc `showtime` tốn 5,870 / 5,756 ms cộng 642 / 587 ms; k6 bão hòa 92.37% / 92.82% CPU | Từ 50 đến 1,600 it/s, truy vấn `seat` và `showtime` đều 0 ms; tại 800 it/s chỉ còn đọc `booked_seat` 48,002 lần (340 / 510 ms, 0.007 đến 0.011 ms/lần) | Xóa 100% truy vấn `seat` và `showtime` nhờ cache P3 và P11; bỏ parse JSON trong `browse.js` (P6) hạ k6 CPU ở 800 it/s xuống 43.84% / 49.98%; điểm nghẽn chuyển sang CPU Java trên 3 core chia sẻ ở 1,200 / 1,600 it/s |
| book | Tại step hỏng (75 / 50 it/s), đọc `seat` 4,512 / 3,010 lần tốn 888 / 550 ms, kèm các lệnh `insert into booking` và `update booking` tách rời | Đọc `seat` bằng 0 ms; hai thao tác giữ ghế và thanh toán thành hai CTE gộp (`ins_booking`, `ins_tx`) tốn 0.186 đến 0.250 ms/lần tại 150 it/s | Xóa 100% truy vấn đọc bảng `seat`, tăng gấp đôi `max held` Run 1 (50 lên 100 it/s); ở 150 it/s cả hai phiên cùng chạm giới hạn I/O đồng bộ `wal_sync` (`iowait` 15.66% / 22.28%) |
| contention | Tại step hỏng (300 / 600 it/s), `findOccupiedSeats` tốn 95,431 ms (6.646 ms/lần) và 68,335 ms (2.825 ms/lần), đọc `seat` 5,888 / 11,598 ms | Tại 800 it/s, `findOccupiedSeats` còn 1,146 ms (0.026 ms/lần) và 921 ms (0.021 ms/lần); đọc `seat` bằng 0 ms | Thời gian trung bình mỗi lần gọi `findOccupiedSeats` giảm 99.61% / 99.68% (nhanh hơn 255.6x / 316.5x so với Run 1) và giảm 99.08% / 99.26% (nhanh hơn 108.7x / 134.5x so với Run 2); điểm nghẽn chuyển lên bão hòa 3 core CPU tại 1,200 it/s |
| race | Tại step hỏng (300 / 400 it/s), `findOccupiedSeats` tốn 149,275 ms (9.238 ms/lần) và 51,148 ms (2.228 ms/lần), đọc `seat` 7,858 / 10,630 ms | Tại 400 it/s, `findOccupiedSeats` còn 343 ms (0.026 ms/lần) và 438 ms (0.027 ms/lần); đọc `seat` bằng 0 ms | Tổng thời gian DB của `findOccupiedSeats` tại 400 it/s giảm 99.33% / 99.14% (nhanh hơn 85.7x / 82.5x mỗi lần gọi so với Phase 1 Run 2), đưa goodput `201` tăng lên 10,939 / 7,880 đơn; trần bão hòa dịch lên 1,200 it/s quanh `delete from booking` |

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
| `pg_stat_wal` (`wal_records` / `wal_fpi` / `wal_bytes`) | 5,850,881 / 14,870 / 609.74 MB (581.49 MiB) | 6,413,724 / 11,753 / 647.32 MB (617.33 MiB) |
| `pg_stat_wal` (`wal_buffers_full`) | 0 | 0 |
| `pg_stat_wal` (`wal_write` và `wal_write_time_ms`) | 206,349 (3,437.98 ms) | 197,797 (5,026.61 ms) |
| `pg_stat_wal` (`wal_sync` và `wal_sync_time_ms`) | 164,912 (297,985.58 ms) | 151,291 (399,258.48 ms) |
| `pg_stat_database` (commit / rollback / deadlock) | 830,610 / 382,840 / 0 | 884,472 / 444,377 / 0 |
| `pg_stat_database` (`blks_hit` / `blks_read` và hit ratio) | 67,251,995 / 34 (99.99995%) | 77,121,944 / 34 (99.99996%) |
| `cinema.booking.db.commit` tổng số lần (`TOTAL_TIME`) | 145,332 (301.55 s) | 132,904 (428.01 s) |
| `cinema.booking.db.commit` (`hold` / `abandon` / `pay`) | 72,706 (150.53 s) / 40,014 (92.20 s) / 32,612 (58.82 s) | 66,492 (217.16 s) / 33,686 (111.79 s) / 32,726 (99.07 s) |

### Kết quả `EXPLAIN (ANALYZE, BUFFERS)` cho các index V12 (P2)

| Truy vấn | Index sử dụng | Thời gian thực thi (Run 1 / Run 2) | Số dòng (Run 1 / Run 2) | Buffer hit (Run 1 / Run 2) |
|---|---|---:|---:|---:|
| Q1 liệt kê suất chiếu theo ngày (`GET /api/showtimes?date=...`) | `ix_showtime_starts_at` (V4) kèm filter `status <> 'CANCELLED'` và `Incremental Sort` | 0.082 ms / 0.088 ms | 60 / 60 | 3 / 3 |
| Q2 quét và dọn Hold hết hạn (`showtime_id, status, expires_at`) | `ix_booking_showtime_status_expires` (V12) | 0.045 ms / 0.058 ms | 10 / 10 | 24 / 25 |
| Q3 phân trang lịch sử booking (`ORDER BY created_at DESC, id DESC LIMIT 20`) | `ix_booking_customer_created_desc` (V12) | 0.015 ms / 0.042 ms | 1 / 20 | 4 / 22 |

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

## Những thay đổi và cải tiến của Phase 2 so với Phase 1

So với commit `4d40ac3` của nhóm Phase 1, mã nguồn `5e5c421` thực hiện các thay đổi cụ thể ở năm mảng kỹ thuật:

| Nhóm công việc | Mã hạng mục | Cơ chế kỹ thuật đã triển khai | Tác động đo được và kiểm chứng (`n = 2`) |
|---|---|---|---|
| Hiệu năng truy vấn, driver và bộ nhớ đệm | P1 đến P13, PR #73 | Chỉ đọc `seat_id` yêu cầu (P1); tinh chỉnh index V12 (P2); cache layout phòng chiếu bất biến (P3); cài `Persistable<UUID>` cho toàn bộ 9 JPA entity và bật `reWriteBatchedInserts=true` (P4, P8); bỏ `BEGIN READ ONLY` ở `account` và cân bằng Tomcat/Hikari 40/40 (P5); bỏ parse JSON thừa trong `browse.js` (P6); phân trang keyset (P7); xóa N+1 và bật GZIP (P9); chuyển thanh toán và giữ ghế `UniqueClaim.hold` sang `JdbcClient` compound CTE kèm padding `IN` và toán tử `= any` (P10, P12, PR #73); cache `showtime` và `PricedSeat` kèm `ETag`/`Cache-Control` (P11); cài `BoundedLruCache` chia shard và cache đọc `AccountService.get` TTL 30 giây (P13). | Tăng max held `account` lên 1,600 it/s (1.33x), `browse` lên 800 / 1,200 it/s (2.00x / 3.00x), `book` lên 100 it/s (2.00x so với Run 1), `contention` và `race` lên 800 it/s (2.00x đến 4.00x); giữ `app.log` sạch 48 INFO, 0 WARN và 0 ERROR suốt 33 step ở cả hai lần chạy. |
| Kiến trúc mô-đun và xử lý tranh chấp ghế | A1 đến A4, C1 đến C3 | Gom quản lý tồn kho ghế về mô-đun `SeatInventory` trong `business` (A1 đến A3); xóa chu trình phụ thuộc và giữ lớp `business` thuần JDK theo [ADR 0001](adr/0001-framework-free-business-layer.vi.md) dưới kiểm soát ArchUnit (A4); triển khai và benchmark 4 chiến lược tranh ghế `unique`, `pessimistic`, `optimistic`, `single-writer` ([ADR 0010](adr/0010-seat-contention-strategies-benchmark-comparison.vi.md), C1); thêm `AntiHoardingGuard` chống giữ ghế hàng loạt (C2); bổ sung kiểm thử deadlock đa luồng bằng Testcontainers (C3). | Toàn bộ 28 step `contention` và `race` trên hai phiên Kaggle qua kiểm tra SQL với 0 deadlock và 0 ghế trùng. |
| Bảo mật và độ tin cậy thanh toán | S1 đến S6 | Giới hạn tần suất token bucket Bucket4j cho auth, login và API kèm `Retry-After` ([ADR 0011](adr/0011-token-bucket-rate-limiting.vi.md), S1); access token ngắn hạn, `refresh_token` xoay vòng (V14) và thu hồi JWT qua `TokenBlacklist` (S2); thanh toán idempotent theo `Idempotency-Key` với bảng `payment_transaction` (V13, S3); quản lý Admin trong DB và bảng `audit_log` chỉ nối thêm ghi nguyên tử cùng giao dịch (V15, S4); chống giả mạo `X-Forwarded-For`, giới hạn cache JWT và cờ Swagger (S5); HTTP security headers CSP, HSTS, Referrer-Policy và Permissions-Policy (S6). | Đóng các lỗ hổng High/Medium ở mục Known issues của Phase 1 và vượt qua các job Gitleaks, Trivy, Newman, Schemathesis trên CI. |
| Sửa lỗi biên và chuẩn hóa hợp đồng API | B1 đến B8, D1 | Chặn tràn số `basePrice` khi tạo suất chiếu (B1); sửa điều kiện `REFUNDED` trong `findOccupiedSeats` (B2); bắt đúng tên constraint SQL trùng email (B3); đồng bộ thứ tự lỗi giữa fake in-memory và PostgreSQL (B4); tắt multipart resolver tránh 500 (B5); trả RFC 9457 `application/problem+json` tại `/error` (B6); tắt ép kiểu scalar sang String trong Jackson (B7); chặn ký tự NUL `\u0000` (B8); đồng bộ OpenAPI 3.1 trong [openapi.json](openapi.json) và xóa ký tự lỗi mã hóa (D1). | Các test hồi quy API và fuzzing Schemathesis trên CI chạy xanh không phát sinh HTTP 500. |
| Quan sát, hạ tầng và vá lỗ hổng phụ thuộc | O1 đến O4, DEP1, DEP2 | Bổ sung `BookingMetrics` đo riêng query, commit, lock wait, deadlock retry và `409` (O1); thiết kế [đề xuất kiến trúc đa instance và failover](loadtest-v1.md#triển-khai-đa-instance-và-failover) (O2); hạ log WARN khi mất cuộc đua ghế (O3); hạ sampling tracing xuống `0.1`, access log `WARN` và tái sử dụng meter theo tag (O4); vá CVE ở Tomcat và Jackson rồi nâng Spring Boot lên `4.1.2` kèm Dockerfile phân tầng, ghim digest và `HEALTHCHECK` (DEP1, DEP2). | Cung cấp đủ số liệu O1 trong `phase2-evidence.txt` và giữ ảnh container sạch lỗ hổng nghiêm trọng. |

## Giới hạn phương pháp đo, yếu tố gây nhiễu và bước tiếp theo

1. **Khác biệt nền tảng CPU và đĩa ảo giữa hai phiên Kaggle.** Hai phiên chạy trên hai loại CPU khác nhau (`Intel Xeon @ 2.20 GHz` ở Run 1 và `AMD EPYC 7B12` ở Run 2), nên 31 trên 33 step chung có p95 chênh lệch trên 10% (20.12% đến 87.04%). Dù vậy, bốn trên năm scenario vẫn chốt cùng một ngưỡng max held giữa hai lần chạy (`account` 1,600, `book` 100, `contention` 800, `race` 800), riêng `browse` dao động từ 800 it/s (Run 1 vượt p95 đúng 9.87 ms ở 1,200 it/s) lên 1,200 it/s (Run 2).
2. **Biến nhiễu hạ tầng và cấu hình bảo vệ.** Các chỉ số cấp SQL và cache (`account` cache hit 97.41% đến 98.30%, bỏ truy vấn `seat` và `showtime` ở `browse`, `findOccupiedSeats` giảm 99.08% đến 99.72%) chứng minh trực tiếp hiệu quả mã nguồn Phase 2. Ngược lại, thông lượng tổng của `book`, `contention` và `race` chịu tác động gộp từ nâng cấp PostgreSQL 14.24 lên 16.15, Spring Boot 4.1.2, bốn cờ JVM, pool 40/40, thay đổi trên `account.js`/`browse.js` và việc tắt bốn cờ mặc định (`RATE_LIMIT_ENABLED`, `ANTI_HOARDING_ENABLED`, `TRACING_SAMPLING_PROBABILITY`, `HTTP_ACCESS_LOG_LEVEL`). Trên cấu hình sản phẩm mặc định, rate limit API 3,000 request mỗi phút sẽ chặn tải trước khi đạt 800 đến 1,600 it/s.
3. **Giới hạn kịch bản k6 và `SLOT_OFFSET` trong notebook.** Ở `account` 2,400 it/s, giới hạn `WARM_VUS = 512` làm rơi 1,778 (Run 1) và 569 (Run 2) iteration dù Tomcat đỉnh chỉ 3 và 4 trên 40 thread. Ở `book`, pha `warmup` chạy 3,001 iteration trong khi `SLOT_OFFSET` chỉ cộng `50 * 60 = 3,000`, gây trùng đúng 1 ghế tại đầu mỗi step 50, 100 và 200 it/s trên cả hai phiên. Nên nâng `WARM_VUS` trong `account.js` và cập nhật `SLOT_OFFSET` theo số iteration thực tế nếu chạy lại để đo trần cao hơn của `account`.
4. **Giới hạn vật lý `wal_sync` ở `book` và đánh đổi goodput ở `race`.** Cả hai lần chạy `book` vẫn chạm trần I/O ghi đĩa tại 150 it/s (`wal_sync_time` chiếm 72.6% đến 89.5% thời gian commit ở Run 1 và 59.1% đến 88.3% ở Run 2). Ở `race` 800 it/s, cả hai phiên đạt `held` nhưng tỷ lệ `409` chiếm 89.21% (Run 1) và 88.56% (Run 2), làm goodput đơn `201` giảm xuống 5,180 và 5,491 so với đỉnh 10,939 và 7,880 ở 400 it/s.
5. **Kế hoạch truy vấn Q1 và phạm vi một instance.** Truy vấn Q1 trên dữ liệu seed chọn `ix_showtime_starts_at` vì chưa có suất chiếu bị hủy; toàn bộ phép đo Kaggle chỉ đại diện cho một API và một PostgreSQL trên 4 vCPU, còn kiểm thử đa instance và failover cần thực hiện trên staging nhiều máy theo [đề xuất kiến trúc đa instance và failover](loadtest-v1.md#triển-khai-đa-instance-và-failover).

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
