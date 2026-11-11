# Impact Analysis - CR-01

## 1. Thong tin chung

- Change Request: CR-01
- Branch: `cr/CR-01-<TenCR>`
- Pull Request: #30 (Closes #19)
- Pham vi: Them tim kiem san pham bang cau tu nhien co ho tro AI, co thanh phan gia lap, cau hinh bat/tat, log va kiem thu 3 muc.

## 2. Chuc nang bi tac dong

| Use case | Tac dong | Bo test hoi quy |
|---|---|---|
| UC02 - Tim kiem san pham | Truc tiep | Test tim kiem hien co |
| UC03 - Loc san pham | Truc tiep | Test loc theo gia/danh muc |
| UC01 - Xem danh sach | Gia tiep | Smoke test trang danh sach |

## 3. Tieu chi chap nhan

1. Cau "giay chay bo duoi 2 trieu" chi tra san pham phu hop.
2. AI loi hoac qua 5 giay thi tim theo tu khoa.
3. AI tra gia tri khong hop le thi bo qua dieu kien do.
4. `Search:AiEnabled=false` thi chi tim theo tu khoa.

## 4. Bo test hoi quy

- Toan bo automated test chay tren CI.
- Test case thu cong tu TH2 (UC02, UC03).
- Checklist smoke test `docs/testing/smoke-test.md`.

## 5. Golden set (CR tich hop AI)

- File prompt: `prompts/search.v1.md`
- So cau kiem tra: 20
- Tieu chi: ty le dat >= 75% (15/20) cho v1; v2 dat 18/20.

## 6. Phat hien khi hien thuc

- (Cap nhat trong PR #30 neu phat hien them tac dong.)
