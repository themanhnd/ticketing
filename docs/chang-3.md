# Chặng 3: Giữ ghế đúng, chống bán trùng

> Thời gian: 08/12/2026 – 30/12/2026
> Kết quả: ghế số và vé đứng không còn bị bán trùng, lượt giữ quá hạn tự được nhả, Redis đứng trước PostgreSQL để chặn sớm, bấm đúp chỉ giữ một lượt. 15 test tự động canh gác.

## 1. Đã xây được gì (inventory-service)

| Thành phần | Việc |
|---|---|
| `SeatRepository.holdIfAvailable` | Giữ ghế số bằng một câu `UPDATE` có điều kiện |
| `SectionStockRepository.takeIfEnough` | Trừ vé đứng nguyên tử |
| `POST /api/holds/standing` | Giữ vé đứng |
| `HoldExpiryJob` + `HoldReleaser` | Mỗi phút nhả lượt giữ quá `expires_at`, đúng một lần |
| `StandingStockGate` + 2 script Lua | Cổng Redis chặn sớm người hết phần |
| `StandingStockReconciler` | Mỗi phút so Redis với PostgreSQL và sửa Redis |
| `IdempotentHoldService` | Header `Idempotency-Key`: gửi lại thì nhận kết quả cũ |

Migration: `V3__create_hold_standing_items.sql`, `V4__add_idempotency_key.sql`.

### Luồng giữ vé đứng

```text
POST /api/holds/standing  (Idempotency-Key: abc)
  1. Key này đã xử lý chưa?      → rồi: trả kết quả cũ
  2. Redis (Lua): còn đủ vé?     → không: 409 ngay, không chạm PostgreSQL
                                 → Redis chết / chưa nạp: đi tiếp xuống PostgreSQL
  3. PostgreSQL (transaction):   UPDATE ... WHERE remaining >= ?   ← quyết định cuối cùng
                                 INSERT holds (UNIQUE idempotency_key)
                                 INSERT hold_standing_items
  4. Bước 3 hỏng                 → trả vé lại cho Redis (bù trừ)
```

## 2. Khái niệm chính

### Race condition và cách chặn

- **Check-then-act**: kiểm tra rồi mới làm, giữa hai việc có khoảng hở. Xảy ra ở Java (`if (status != AVAILABLE)`), ở Redis (`GET` rồi `DECR`), ở cả job nhả ghế.
- **Lost update**: hai người cùng đọc 10, cùng ghi 9. Một lượt trừ biến mất.
- **Cách chặn chung: gộp kiểm tra và ghi thành MỘT thao tác nguyên tử.** Đổi công nghệ không làm hết race condition, gộp thao tác mới hết.

| Nơi | Thao tác nguyên tử |
|---|---|
| Ghế số | `UPDATE seats ... WHERE id IN (...) AND status = 'AVAILABLE'` rồi đếm số dòng |
| Vé đứng | `SET remaining = remaining - ? WHERE remaining >= ?` (DB tính, không phải Java tính) |
| Nhả lượt giữ | `UPDATE holds SET status = 'EXPIRED' WHERE id = ? AND status = 'ACTIVE'` |
| Redis | Script Lua |
| Bấm đúp | Ràng buộc `UNIQUE (idempotency_key)` |

### Ba kiểu khoá

Câu dễ nhớ: **bi quan thì xếp hàng, lạc quan thì chạy đua.**

| | Bi quan | Lạc quan | UPDATE có điều kiện |
|---|---|---|---|
| Cách làm | `SELECT ... FOR UPDATE` | `@Version`, kiểm tra lúc ghi | Kiểm tra và ghi trong một câu |
| Người đến sau | Đứng chờ | Làm hết rồi mới biết thua | Khớp 0 dòng, thua ngay |
| Hợp khi | Phải đọc nhiều rồi mới quyết định, tranh chấp cao | Tranh chấp hiếm (hai admin sửa một trận) | Điều kiện viết gọn được trong `WHERE` |
| Bẫy | Deadlock nếu không khoá theo thứ tự (`ORDER BY id`) | Lỗi ném ra **lúc commit, ngoài proxy**: `try/catch` trong method không bắt được | Mất lý do thất bại, phải truy vấn thêm để giải thích |

### Dòng nóng (hot row)

Ghế số: mỗi người tranh một dòng khác nhau. Vé đứng: **mọi người tranh cùng một dòng**, phải lần lượt và mỗi người chờ đều giữ một kết nối DB. Đó là lý do đặt Redis phía trước.

### Redis giữ tồn kho khác Redis làm cache

- PostgreSQL là **nguồn sự thật**, Redis chỉ là **cổng chặn sớm**. Redis sai thì vẫn không bán vượt.
- Redis **thừa** vé: vô hại, PostgreSQL từ chối. Redis **thiếu** vé: mất khách (bán thiếu). Vì vậy luôn chọn thứ tự khiến Redis lệch về phía ít hại, và có đối soát để sửa phần còn lại.
- `appendonly yes`: ghi xuống đĩa. `everysec` có thể mất khoảng 1 giây cuối nếu mất điện.
- `noeviction`: đầy bộ nhớ thì báo lỗi, không tự xoá key.
- Lua: Redis chạy trọn script rồi mới nhận lệnh khác. `INCRBY` trên key chưa có sẽ tự tạo key từ 0, nên phải kiểm tra `EXISTS` trước khi cộng trả.
- **Fail open**: Redis chết thì đi thẳng PostgreSQL, vẫn bán được nhưng DB gánh hết tải. **Fail closed**: trả 503 để bảo vệ DB. Dự án chọn fail open.

### Đối soát (reconciliation)

- Chỉ sửa khi thấy **cùng một độ lệch hai lần liên tiếp**: lệch thoáng qua có thể là giao dịch đang chạy dở.
- **Cộng phần chênh lệch** (`INCRBY`), không `SET` đè, để không làm mất lượt trừ xen giữa.

### Idempotency

- Cùng key, cùng nội dung → trả kết quả cũ. Cùng key, khác nội dung → từ chối.
- "Tìm trước" chỉ để chạy nhanh. Thứ chặn thật là `UNIQUE`.
- Bắt lỗi `UNIQUE` phải ở **ngoài** transaction đã hỏng, nên `IdempotentHoldService` là class riêng.

### Viết test cho lỗi đồng thời

- **Đỏ trước, xanh sau**: test phải bắt được lỗi thì mới đáng tin.
- `CountDownLatch` làm tiếng súng xuất phát để các luồng chồng lên nhau nhiều nhất.
- Kiểm tra **bất biến**: đã giữ + còn lại = tổng.
- **Phá code mà test vẫn xanh thì test chưa bảo vệ chỗ đó.** Gọi job hai lần *nối tiếp* không phát hiện được lỗi khi hai job chạy *cùng lúc*.
- Giả lập thời gian bằng cách sửa `expires_at`, không ngồi chờ.

## 3. Số đo

| Thí nghiệm | Trước | Sau |
|---|---|---|
| 20 người bấm một ghế, lặp cho 10 ghế: số lượt được báo thành công | 76 | **10** |
| 50 người tranh 10 vé đứng (PostgreSQL) | 50 thắng, còn lại 7 | **10 thắng, còn lại 0** |
| 50 người tranh 10 vé (Redis): `GET` + `DECR` so với Lua | còn −17 | **còn 0** |
| 5 job cùng nhả một lượt giữ | nhả 2 lần, `remaining` = 5 (sai) | **nhả 1 lần, `remaining` = 3** |
| Dọn lượt giữ kẹt từ Chặng 2 | 102 lượt, 39 ghế kẹt | **0** |
| Redis lệch sau khi bị tắt | 8003 / 8000 | **8000 / 8000**, tự sửa |

Khoá lạc quan (nhánh `experiment/locking`): 20 luồng, 1 thắng, 9 thua do version, 10 thua do thấy `HELD`. Số 10 là kích thước pool kết nối HikariCP.

## 4. Quyết định thiết kế và lý do

| Quyết định | Lý do |
|---|---|
| `UPDATE` có điều kiện cho ghế và vé đứng | Tranh chấp cao, điều kiện gói gọn trong `WHERE` |
| Luật tranh chấp nằm trong SQL, không trong entity | Entity là bản sao trong bộ nhớ, có thể đã cũ |
| Tách `HoldReleaser`, `StandingHoldWriter` | Mỗi lượt một transaction ngắn; tránh self-invocation; không gọi Redis trong transaction |
| PostgreSQL trước, Redis sau khi trả vé | Sập giữa chừng thì Redis chỉ thiếu vé, không thừa |
| Job nhả tối đa 100 lượt mỗi lần | Mỗi lần chạy kết thúc nhanh |
| Khu chưa nạp lên Redis thì hỏi PostgreSQL | Chậm hơn nhưng vẫn đúng |

## 5. Những "bẫy" đã gặp

| Triệu chứng | Nguyên nhân | Cách sửa |
|---|---|---|
| `TestcontainersConfiguration is not public` | Package con vẫn là package khác | Thêm `public` |
| `Found more than one migration with version 3` | `target/` còn file từ nhánh thí nghiệm | `./mvnw clean ...` |
| `No qualifying bean of type HoldService` dù code đúng | Nhiều khả năng IntelliJ và Maven cùng ghi vào `target/` | Tắt app trong IntelliJ, chạy `clean verify` |
| `No default constructor for entity Hold` | Xoá mất constructor rỗng | Thêm lại `protected Hold() {}` |
| Thí nghiệm ra 0 người thành công | Ghế đã bị giữ từ lần chạy trước | Dùng dữ liệu mới, đếm mọi mã HTTP bằng `sort \| uniq -c` |
| Vé hết hạn mà không ai mua lại được | Job trả vé cho PostgreSQL nhưng quên Redis | Trả cả hai nơi |
| Key idempotency không có tác dụng, không báo lỗi | Truyền nhầm `null` giữa đường | Đọc lại đường đi của tham số |
| Test xanh nhưng API vẫn sai | Controller gọi thẳng `HoldService`, test không đi qua controller | Bỏ `HoldService` khỏi controller; cần `@WebMvcTest` |
| Lệnh `curl`, `psql` lỗi cú pháp | Biến `$SEC` trống ở terminal khác | Gán lại biến |
| `git push` đòi mật khẩu | Remote dùng HTTPS | SSH key, `git remote set-url` |
| `expiresAt` lần hai khác lần một | Java giữ nano giây, PostgreSQL giữ micro giây | Không so bằng tuyệt đối |

## 6. Lệnh hay dùng

```bash
./mvnw clean verify -pl inventory-service
./mvnw test -pl inventory-service -Dtest=HoldConcurrencyTest

docker exec ticketing-redis-1 redis-cli GET stock:standing:2
docker exec ticketing-redis-1 redis-cli --eval /tmp/take.lua stock:demo , 1

# So hai kho
echo "Redis:      $(docker exec ticketing-redis-1 redis-cli GET stock:standing:2)"
echo "PostgreSQL: $(docker exec ticketing-postgres-1 psql -U inventory_svc -d inventory_db -At -c 'SELECT remaining FROM section_stocks WHERE section_id = 2')"

# Nhánh thử nghiệm
git switch -c wip/ten-viec
git merge --squash wip/ten-viec
```

## 7. Tự kiểm tra

1. Vì sao `if (status != AVAILABLE)` không chặn được, mà `WHERE status = 'AVAILABLE'` lại chặn được?
2. `SET remaining = 9` và `SET remaining = remaining - 1` khác nhau thế nào khi có hai người cùng lúc? Vì sao `CHECK (remaining >= 0)` không phát hiện ra lỗi?
3. Bi quan và lạc quan khác nhau ở đâu? Khi nào dùng cái nào?
4. Vì sao không thể `try/catch` lỗi khoá lạc quan ngay trong method `@Transactional`?
5. Bỏ `AND status = 'ACTIVE'` trong `markExpired` thì chuyện gì xảy ra khi hai job chạy cùng lúc?
6. Mỗi lệnh Redis đều nguyên tử, vậy tại sao `GET` rồi `DECR` vẫn sai?
7. Redis thừa vé và Redis thiếu vé: cái nào nguy hiểm hơn, vì sao?
8. Vì sao đối soát phải thấy lệch hai lần liên tiếp, và vì sao dùng `INCRBY` thay vì `SET`?
9. `Idempotency-Key` đã "tìm trước" rồi, sao vẫn cần `UNIQUE`?

## 8. Việc còn treo

- [ ] **Chặng 4**: hai đơn `PENDING` bên order-service có lượt giữ đã hết hạn mà order không biết
- [ ] **Chặng 4**: order-service chưa gửi `Idempotency-Key`, và chưa đặt được vé đứng
- [ ] **Chặng 7**: công tắc tạm dừng mở bán (kill switch)
- [ ] **Chặng 8**: nhiều bản inventory cùng đối soát sẽ sửa Redis nhiều lần, cần khoá để mỗi lúc một bản chạy job
- [ ] Chưa có `@WebMvcTest` cho `HoldController`
- [ ] Handler `DataIntegrityViolationException → 409` vẫn bắt quá rộng
- [ ] `.run/` mới có cấu hình của inventory, thiếu event và order

## 9. Ghi chú của tôi

> Tự viết bằng lời của mình: điều khó nhất, điều bất ngờ nhất, nếu làm lại sẽ làm khác ở đâu.

-