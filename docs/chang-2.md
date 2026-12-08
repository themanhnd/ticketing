# Chặng 2: Nhiều service gọi nhau qua REST

> Thời gian: 15/10/2026 – 08/12/2026
> Kết quả: 3 service (event, inventory, order) chạy song song, mỗi service một database riêng, gọi nhau qua HTTP. Tạo được đơn hàng đầu tiên: order hỏi giá ở event, giữ ghế ở inventory, lưu đơn ở order.

## 1. Đã xây được gì

| Service | Cổng | Database | Việc chính |
|---|---|---|---|
| event-service | 8081 | `event_db` | Sân, trận, khán đài, giá vé (từ Chặng 1) |
| inventory-service | 8082 | `inventory_db` | Sinh ghế, xem sơ đồ ghế, giữ ghế |
| order-service | 8083 | `order_db` | Tạo đơn, tính tiền |

### API mới

| Service | API | Việc |
|---|---|---|
| inventory | `POST /api/events/{eventId}/seats/generate` | Hỏi event-service rồi sinh ghế số và số chỗ đứng |
| inventory | `GET /api/events/{eventId}/seats?sectionId=` | Sơ đồ ghế của một khu |
| inventory | `POST /api/holds` | Giữ ghế 10 phút (bản "ngây thơ", còn lỗi giữ trùng) |
| order | `POST /api/orders` | Hỏi giá → giữ ghế → lưu đơn `PENDING` |
| order | `GET /api/orders/{id}` | Xem đơn |

### Cấu trúc repo

```text
ticketing/
├── pom.xml                 parent + aggregator, quản lý version chung
├── mvnw, .mvn/             Maven Wrapper dùng chung
├── compose.yaml            MỘT PostgreSQL cho mọi service
├── infra/postgres/init/    tạo 3 user + 3 database lúc khởi tạo
├── .run/                   cấu hình chạy IntelliJ, dùng chung mọi máy
├── event-service/
├── inventory-service/      client/  common/  seat/  hold/
├── order-service/          client/  common/  order/
└── docs/
```

### Luồng tạo đơn

```text
Khách → order-service
         1. GET  event-service /api/events/{id}   → bảng giá theo khu      (chỉ đọc)
         2. POST inventory     /api/holds         → holdId + khu của ghế   (gây thay đổi)
         3. Tính tiền: mỗi ghế lấy giá khu của nó
         4. Lưu đơn PENDING, kèm giá lúc mua
```

## 2. Khái niệm chính

### Maven multi-module

- **Parent** (`<parent>`): module con **thừa hưởng** cấu hình (version Java, plugin, `dependencyManagement`).
- **Aggregator** (`<modules>`): pom gốc **gom** các module để build một lần. Pom gốc của dự án đóng cả hai vai, `<packaging>pom</packaging>`.
- `<dependencyManagement>` chỉ **khai báo version**, không thêm thư viện nào. `<dependencies>` mới thật sự thêm thư viện. Nhờ vậy module con viết dependency không cần `<version>`.
- `./mvnw verify` ở gốc build mọi module theo thứ tự (Reactor). `-pl inventory-service` chỉ build một module, `-am` build kèm các module nó phụ thuộc.
- Thêm service mới: copy pom của service cũ, sửa 3 dòng, thêm `<module>` vào pom gốc.

### Database-per-service

- Một container PostgreSQL, nhưng mỗi service một **user** và một **database** riêng, `REVOKE CONNECT ... FROM PUBLIC`. Service này **không thể** kết nối database của service kia (đã thử: `permission denied for database`).
- Khoá ngoại chỉ dùng được **trong cùng database**: `seats.hold_id → holds(id)` có, `seats.event_id` thì không. Ranh giới là database, không phải bảng.
- Mất khoá ngoại xuyên service = mất sự đảm bảo của DB. Muốn biết sự kiện có tồn tại không thì phải **hỏi qua API**.

### Gọi service khác

- **`RestClient`** viết tay: `.get().uri().retrieve().body()`, linh hoạt từng request.
- **`@HttpExchange`**: khai báo interface, Spring sinh code gọi HTTP (giống Spring Data sinh SQL). Đăng ký bằng `@ImportHttpServices(group = ...)`, địa chỉ ở `spring.http.serviceclient.<nhóm>.base-url`.
- Mẫu hai lớp cho mỗi service đích: **`XxxApi`** (interface, Spring lo gọi HTTP) + **`XxxClient`** (dịch lỗi sang ngôn ngữ của service mình). Phần còn lại của code chỉ biết `XxxClient`.
- **Tolerant reader**: mỗi service tự khai báo DTO với **đúng các trường mình cần** (inventory đọc `capacity`, order đọc `price` từ cùng một JSON). Jackson bỏ qua trường lạ. Trường có thể thêm giá trị mới (`status`) thì để `String`, không dùng enum.
- Không dùng chung class DTO giữa các service: dùng chung là trói hai service vào nhau.
- **Snapshot**: đơn lưu giá **lúc mua**, không hỏi lại event mỗi lần xem đơn. Giá đổi sau này không ảnh hưởng đơn cũ.
- API nên **trả về thứ người gọi cần** (hold trả kèm `sectionId` của từng ghế) để người gọi khỏi phải gọi thêm.

### Lỗi khi gọi service khác

| Tình huống | Trả cho khách | Ai dịch |
|---|---|---|
| Service kia trả 404 | 404 | `XxxClient` bắt `HttpClientErrorException.NotFound` |
| Service kia trả 409 kèm lý do | 409, **giữ nguyên lý do** | `InventoryClient.detailOf()` đọc `ProblemDetail.detail` |
| Không kết nối được, quá timeout, service kia trả 5xx | 503 | Bắt `ResourceAccessException`, `HttpServerErrorException` |
| Bug của chính mình | 500 | Lưới an toàn `Exception.class` |

- Gom mọi thứ thành 500 thì người gọi (và Resilience4j ở Chặng 7) không biết có nên thử lại không.
- Dịch lỗi ở **client**, không ở `GlobalExceptionHandler`: chỉ client biết "404 từ `/api/events/{id}` nghĩa là sự kiện không tồn tại".

### Timeout và lỗi dây chuyền

- `spring.http.clients.connect-timeout: 2s`, `read-timeout: 3s`.
- Service kia **tắt hẳn**: bị từ chối ngay (~0,04–0,08 s). Service kia **treo**: không có timeout thì chờ mãi, thread của Tomcat bị giữ hết, service mình chết theo dù không có bug. Đó là **cascading failure**.

### Transaction và lời gọi mạng

- Không gọi HTTP bên trong `@Transactional`: suốt lúc chờ mạng, transaction giữ một kết nối DB không dùng. HikariCP mặc định chỉ có 10 kết nối.
- Tách phần ghi DB sang bean khác (`SeatWriter`). Không thể để `@Transactional` trên một method rồi gọi `this.write()`: lời gọi trong cùng object **bỏ qua proxy** của Spring, `@Transactional` bị lờ đi trong im lặng (**self-invocation**).
- Transaction là "tất cả hoặc không gì cả": lỗi giữa chừng thì mọi thay đổi bị huỷ (đã thấy: không có lượt giữ mồ côi khi giữ ghế bị 409).

### Thứ tự các bước khi gọi nhiều service

- Làm các bước **chỉ đọc** trước, bước **gây thay đổi** sau cùng. Hỏng ở bước đọc thì chẳng có gì phải dọn (thí nghiệm B).
- Nhưng hỏng **sau** bước gây thay đổi thì dữ liệu hai bên lệch nhau (thí nghiệm C). Không có transaction nào bao trùm được hai database của hai service.

### Race condition: giữ trùng ghế

- `if (status != AVAILABLE)` trong Java là **check-then-act**: kiểm tra trên bản sao trong bộ nhớ, giữa lúc kiểm tra và lúc ghi có một khoảng hở.
- Câu `UPDATE` do Hibernate sinh ra chỉ có `WHERE id = ?`, không kiểm tra lại trạng thái, nên request sau **ghi đè** request trước (**lost update**).
- Test tuần tự chạy đúng không có nghĩa là code đúng. Bug này chỉ lộ ra khi nhiều request chạy **song song**.

## 3. Quyết định thiết kế và lý do

| Quyết định | Lý do |
|---|---|
| Một PostgreSQL, nhiều database | Tiết kiệm RAM khi học, vẫn cô lập dữ liệu thật bằng quyền `CONNECT` |
| `HTTP Service Client` (`@HttpExchange`), không dùng OpenFeign | Có sẵn trong Spring, Spring Cloud OpenFeign đã ngừng phát triển tính năng mới |
| Inventory **chép** số liệu khu khi sinh ghế | Đường đi nóng (xem ghế, giữ ghế) không phụ thuộc event-service |
| Chỉ sinh ghế khi sự kiện `ON_SALE` | Sau khi mở bán, danh sách khu không đổi nữa |
| Hai bảng `seats` và `section_stocks` | Ghế số cần biết **chiếc nào**, vé đứng chỉ cần **còn bao nhiêu** |
| `holds` là bảng riêng, id `UUID` | Một lượt giữ nhiều ghế, có hạn; UUID không đoán được như số tự tăng |
| Đơn lưu `price` của từng ghế | Snapshot giá lúc mua |
| `UNIQUE (hold_id)` trong `orders` | Một lượt giữ chỉ tạo được một đơn, kể cả khi khách bấm hai lần |
| Bật gzip cho inventory | Sơ đồ ghế giảm 11 lần dung lượng; sau này chuyển lên gateway |
| Để nguyên lỗi giữ trùng ghế | Chặng 3 sẽ so sánh các cách sửa bằng đúng thí nghiệm này |

## 4. Số đo (máy local)

| Đo gì | Kết quả |
|---|---|
| Sinh 5.000 ghế (5.000 câu INSERT riêng lẻ, `IDENTITY`) | 1,4 s |
| Sơ đồ 5.000 ghế, không nén | 261 KB, 44 ms |
| Sơ đồ 5.000 ghế, gzip, lần đầu sau khởi động | 24 KB, 464 ms (JVM còn "nguội") |
| Sơ đồ 5.000 ghế, gzip, đã chạy nóng | 24 KB, ~24 ms |
| 20 người cùng giữ một ghế, lặp cho 10 ghế | **76 lượt giữ thành công / 10 ghế** |
| Tạo đơn khi inventory tắt | 503 sau 0,078 s |

Mục tiêu Chặng 3: chạy lại thí nghiệm 20 người/ghế và được **10 / 10**.

## 5. Các thí nghiệm

| Thí nghiệm | Kết quả | Bài học |
|---|---|---|
| `inventory_svc` kết nối `event_db` | `permission denied` | Cô lập dữ liệu được DB thực thi |
| Chèn ghế `event_id = 999999` thẳng vào DB | Lọt qua | DB không kiểm tra được dữ liệu ở service khác |
| Sinh ghế cho sự kiện không tồn tại | Trước: 500. Sau: 404 | Phải dịch lỗi của service kia |
| Tắt event, sinh ghế | Trước: 500. Sau: 503 | |
| Event treo 30 s | Không timeout: chờ 30 s. Có timeout: 503 sau 3 s | Timeout chống lỗi dây chuyền |
| Tắt event, xem sơ đồ ghế | Vẫn chạy | API dùng dữ liệu của mình thì độc lập |
| Giữ ghế 5002, 5003 khi 5002 đã bị giữ | 409, không có lượt giữ mồ côi, 5003 vẫn trống | Transaction rollback |
| 20 request song song cho một ghế | Nhiều người cùng được báo thành công | Race condition, lost update |
| A. Tắt inventory, đặt vé | 503, không có đơn | |
| B. Tắt event, đặt vé | 503, ghế vẫn `AVAILABLE` | Bước chỉ đọc đặt trước |
| C. Giữ ghế xong, lưu đơn hỏng | Ghế `HELD` mãi, không có đơn; khách nhận 409 "dữ liệu bị trùng" (sai sự thật) | Dữ liệu xuyên service lệch nhau; handler bắt quá rộng nói dối người dùng |

### Thí nghiệm C dẫn tới đâu

Cần **hai lớp**:
- **Bù trừ ngay** (Chặng 4): lưu đơn hỏng thì báo inventory nhả lượt giữ. Nhưng lời báo đó cũng có thể hỏng, nên Chặng 4 dùng outbox + Kafka để thông báo không bao giờ mất.
- **Lưới an toàn** (Chặng 3): job `@Scheduled` nhả các lượt giữ quá `expires_at`. Dù mọi thứ khác hỏng, ghế cũng chỉ kẹt tối đa 10 phút.

## 6. Những "bẫy" đã gặp

| Triệu chứng | Nguyên nhân | Cách sửa |
|---|---|---|
| `password authentication failed for user "event_svc"` | Script init nằm nhầm chỗ, không chạy | Đặt đúng `ticketing/infra/...`; script trong `docker-entrypoint-initdb.d` **chỉ chạy khi volume trống** → `docker compose down -v` |
| Máy Windows còn container và volume vô danh cũ | `compose.yaml` cũ không đặt tên volume | `docker rm -f`, `docker volume rm`; luôn đặt tên volume |
| `'files' content [../compose.yaml] must exist` | IntelliJ chạy app từ thư mục gốc. Cấu hình IntelliJ đi theo **project**, không theo máy | Template Working directory = `$MODULE_WORKING_DIR$`; lưu cấu hình vào `.run/` và commit |
| Ô Working directory không thấy trong IntelliJ | Giao diện mới ẩn bớt ô | **Modify options → Working directory** |
| `mvnw.cmd` luôn báo bị sửa khi clone mới | Chuyển `.gitattributes` lên gốc giữa chừng | `git add --renormalize .` |
| Commit mang email công ty | `user.email` toàn cục của máy công ty | `git config user.email` riêng cho repo |
| Lỡ commit `Thread.sleep` thí nghiệm | Không xem kỹ trước khi commit | Commit sửa; luôn chạy `git diff --staged` trước khi commit |
| Lỡ commit file `.docx` 20 MB vào repo public | `git add .` cuốn cả file lạ | `git rm --cached` + `git commit --amend` + `git push --force-with-lease`; thêm `*.docx` vào `.gitignore` |
| Migration `V2` không chạy | Chưa khởi động lại app. `./mvnw verify` chạy trên DB của Testcontainers, không phải DB local | Khởi động lại app; xem log Flyway "validated N migrations" |
| Sơ đồ ghế chỉ 139 bytes, giữ ghế 1, 2 báo 404 | Dữ liệu mỗi máy khác nhau; `IDENTITY` **không quay về 1** sau khi `DELETE` | Kiểm tra dữ liệu trước khi nghi ngờ code; không phụ thuộc id cụ thể |
| IntelliJ Database: `permission denied for database "event_db"` | Kết nối bằng `inventory_svc` nhưng IntelliJ mở mọi database | Tab Schemas chỉ tích database của chính user đó; mỗi service một kết nối |
| Lần đo đầu chậm gấp 10 lần | JVM chưa "nóng" | Luôn đo nhiều lần, bỏ lần đầu |
| Thí nghiệm "tắt event" lại tạo được đơn | Event vẫn đang chạy | Kiểm tra `/actuator/health` trước khi kết luận |
| Kết quả 409 chưa chứng minh code mới | Request dừng ở bước kiểm tra trước khi tới đoạn code cần thử | Chắc chắn đường đi của request **thật sự đi qua** đoạn code cần kiểm tra |

## 7. Lệnh hay dùng

```bash
./mvnw verify                                   # build + test mọi module
./mvnw verify -pl inventory-service             # chỉ một module
./mvnw spring-boot:run -pl order-service        # chạy một service

docker exec -it ticketing-postgres-1 psql -U inventory_svc -d inventory_db -c "\dt"
docker exec -it ticketing-postgres-1 psql -U order_svc -d order_db \
  -c "SELECT version, description FROM flyway_schema_history;"

curl -i http://localhost:8082/actuator/health
curl -s -o /dev/null -w "%{size_download} bytes, %{time_total}s\n" <url>
curl -s --compressed -o /dev/null -w "%{size_download} bytes\n" <url>

# 20 request song song
seq 20 | xargs -P 20 -I{} curl -s -o /dev/null -w "%{http_code}\n" -X POST <url> \
  -H "Content-Type: application/json" -d '<json>' | sort | uniq -c

git diff --staged --stat                        # xem trước khi commit
git commit --amend --no-edit                    # sửa commit cuối (chưa ai dùng)
git push --force-with-lease                     # đẩy đè, chỉ trên nhánh của riêng mình
```

## 8. Tự kiểm tra

1. Parent pom và aggregator pom khác nhau thế nào? `dependencyManagement` khác `dependencies` thế nào?
2. Vì sao `seats.event_id` không có `REFERENCES`, còn `seats.hold_id` thì có?
3. Event-service trả 404 thì inventory nên trả gì? Event-service tắt thì sao? Vì sao không gom hết thành 500?
4. Không có timeout thì chuyện gì xảy ra khi event-service **treo** (không phải tắt)?
5. Vì sao lời gọi HTTP phải nằm ngoài transaction? Vì sao `@Transactional` trên method gọi bằng `this.write()` bị bỏ qua?
6. Event-service tắt: API nào của inventory còn chạy, API nào không, vì sao?
7. Vì sao `if (status != AVAILABLE)` không chặn được hai người cùng giữ một ghế?
8. Khi tạo đơn, vì sao hỏi giá trước rồi mới giữ ghế? Nếu lưu đơn hỏng sau khi đã giữ ghế thì cần những cơ chế nào?
9. Khi nào dùng `RestClient` viết tay, khi nào dùng `@HttpExchange`?

## 9. Việc còn treo

- [ ] Chặng 3: sửa lỗi giữ trùng ghế, chạy lại thí nghiệm 20 người/ghế, mục tiêu 10 / 10
- [ ] Chặng 3: job nhả lượt giữ hết hạn (ghế 5070, 5071 đang kẹt từ thí nghiệm C)
- [ ] Handler `DataIntegrityViolationException → 409` bắt quá rộng: lỗi nội bộ cũng thành "dữ liệu bị trùng"
- [ ] Chưa có test tự động cho inventory và order (`@WebMvcTest` cho controller, test cho `XxxClient` với `MockRestServiceServer`)
- [ ] Còn từ Chặng 1: test giá trị biên tổng sức chứa đúng bằng sức chứa sân; thí nghiệm làm hỏng `publish()`
- [ ] Cấu hình `.run/` cho event-service và order-service

## 10. Ghi chú của tôi

> Phần này tự viết bằng lời của mình: điều gì khó nhất, điều gì bất ngờ nhất, nếu làm lại sẽ làm khác ở đâu.

-