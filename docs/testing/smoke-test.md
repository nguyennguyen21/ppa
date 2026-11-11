# Smoke Test Checklist

## 1. Chay ung dung

- Build thanh cong.
- Ung dung khoi dong khong loi.

## 2. Chuc nang co ban

- Xem danh sach san pham.
- Tim kiem theo tu khoa.
- Loc theo gia/danh muc.

## 3. CR-01 - Tim kiem bang cau tu nhien

- Tim kiem "giay chay bo duoi 2 trieu" tra ket qua phu hop.
- Tat tinh nang (`Search:AiEnabled=false`): chi tim theo tu khoa, he thong van chay nhu v1.0.0.
- AI loi/timeout: fallback tim theo tu khoa.

## 4. Cau hinh va bao mat

- Khong co secret trong code.
- `.env.example` day du.
- Log khong lo secret/du lieu ca nhan.

## 5. Ket qua

| STT | Kiem tra | Ket qua | Ghi chu |
|---|---|---|---|
| 1 | Build |  |  |
| 2 | Khoi dong |  |  |
| 3 | Tim kiem tu khoa |  |  |
| 4 | CR-01 cau tu nhien |  |  |
| 5 | Tat tinh nang |  |  |