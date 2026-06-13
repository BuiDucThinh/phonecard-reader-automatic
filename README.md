# Axon Card Reader – Máy đọc nhanh thẻ cào

## Giới thiệu

Đây là project thiết kế và hiện thực **máy đọc nhanh mã thẻ cào**, sử dụng điện thoại Android làm bộ xử lý ảnh/OCR kết hợp với cơ cấu cơ khí (CNC) để di chuyển camera qua từng ô thẻ.

## Nguyên lý hoạt động

1. Thẻ cào được đặt cố định trên khung cơ khí, chia thành các ô (mã thẻ, số seri...).
2. Điện thoại Android (gắn trên cơ cấu di chuyển) chụp ảnh từng ô và dùng app xử lý ảnh bằng thư viện OCR để nhận diện ký tự.
3. Sau khi đọc được một ô, app lưu kết quả vào thẻ nhớ.
4. App giao tiếp qua **Bluetooth** với board điều khiển (master), gửi lệnh để hệ cơ khí (slave – điều khiển động cơ bước) di chuyển điện thoại sang ô đọc kế tiếp.
5. Quá trình lặp lại cho đến khi đọc hết toàn bộ các ô trên thẻ.

## Cấu trúc thư mục

- **Android/AxonCardReader/** – Source code app Android (chụp ảnh, OCR, lưu thẻ nhớ, giao tiếp Bluetooth).
- **mastercode_control_cnc_board/** – Firmware Arduino cho board master, nhận lệnh từ điện thoại qua Bluetooth/Serial và điều khiển/báo hiệu vị trí đọc.
- **slaver-cnc-StepperControlIRMatrix/** – Firmware Arduino cho board slave, điều khiển động cơ bước (dùng AccelStepper/MultiStepper) để di chuyển cụm camera theo ma trận các ô thẻ.
- **Electric/** – Tài liệu phần điện: sơ đồ Arduino CNC Shield, driver DRV8825, động cơ bước KH42J, kit CNC Keyestudio.
- **Mechanic/** – Bản vẽ cơ khí (CorelDRAW, AutoCAD, SolidWorks/STL) của khung máy và cơ cấu chuyển động (TargetMotion 4040).
- **video demo/** – Video demo hoạt động của máy (Axon Demonstration.mp4, Demo.mp4).

## Thành phần phần cứng

- Điện thoại Android (camera + OCR + Bluetooth).
- Board điều khiển chính (master) – Arduino.
- Board điều khiển động cơ bước (slave) – Arduino Nano + Arduino CNC Shield + driver DRV8825 + động cơ bước Nema/KH42J.
- Khung cơ khí chuyển động theo 2 trục (X-Y) dựa trên thiết kế TargetMotion 4040.

## Hình ảnh thực tế

Bản chạy thử:

![Chạy thử](./deployImages/ch%E1%BA%A1y%20th%E1%BB%AD.PNG)

Phiên bản nâng cấp sau cùng:

![Phiên bản nâng cấp sau cùng](./deployImages/phi%C3%AAn%20b%E1%BA%A3n%20n%C3%A2ng%20c%E1%BA%A5p%20sau%20c%C3%B9ng.PNG)

## Video demo

- https://www.youtube.com/watch?v=KQGKReL7zQM
- https://www.youtube.com/watch?v=N8S_6UEVbdQ
- https://www.youtube.com/shorts/ttJdQcV-G3E
