# SMP Market v1.1.0 — Đại Thương Hội Hoàng Gia (Fabric 1.20.1)

Hệ thống Chợ NPC Trung Cổ gồm **4 thương nhân chuyên biệt**, sử dụng trực tiếp 4 đồng tiền xu từ mod `smp_currency` (`copper_coin`, `silver_coin`, `gold_coin`, `platinum_coin`) và tích hợp sẵn toàn bộ 23 loài cá từ `smp_fishing` v1.1.1.

## 1. Thông số kinh tế mặc định (`config/smp_market.json`)
- **Mốc chuẩn:** `1 Kim cương = 100 Đồng (1 Vàng)`.
- **Thuế bán (`sellTaxPercent`):** **`90%`** (người chơi thực nhận **`10%`** giá gốc).
- **Thuế mua (`buyTaxPercent`):** **`0%`** (giữ đúng giá gốc).
- **Thưởng Huyền thoại tại Garmond:** **`×100`**, **MIỄN THUẾ `0%`** — CHỈ áp dụng cho **29 món trang bị chiến đấu & công cụ chính** trong `legendaryWhitelist`.
- **5 món tiện ích & trạm rèn bị loại khỏi ×100** (`flint_and_steel`, `shears`, `smithing_table`, `blast_furnace`, `anvil`): mặc định **`STANDARD_TAXED`** (hạ về giá Chuẩn và trừ đủ 90% thuế). Có thể đổi sang **`REJECT`** để từ chối hẳn.
- **Thuế tại Corvus (`corvusTaxExemptPercent`):** Mặc định **`0%`** cho **5 loài Boss T5** trong `corvusTaxExemptIds` (**trả đúng giá gốc, KHÔNG nhân ×100**). Các loài T1–T4 vẫn chịu thuế bán `90%`. **Không tách phẩm chất** (`supportsForgeQuality = false`).

## 2. Bốn NPC Thương Hội
1. **Malakor · Thương Nhân Quặng** — MUA & BÁN 16 mặt hàng quặng/khoáng sản.
2. **Garmond · Đại Thương Nhân Quân Giới** — MUA & BÁN 34 món trang bị & trạm rèn, tự động nhận diện phẩm chất `Lỗi` (`×0.60`), `Chuẩn` (`×1.00`), `Tinh xảo` (`×1.25`), `Huyền thoại` (`×100`, miễn thuế với 29 món whitelist).
3. **Margaret · Lái Buôn Nông Sản** — **CHỈ THU MUA** 17 lô nông sản (tab Mua bị khóa bằng ấn sáp đỏ).
4. **Corvus · Lão Ngư Thương Hội** *(Mới ở v1.1.0)* — MUA & BÁN đủ **23 loài cá `smp_fishing`**, lọc theo `Hết / T1 / T2 / T3 / T4 / T5`, **không tách phẩm chất**:
   - **T1–T3 (14 loài):** bắt buộc mua & bán theo **lô ×10** (không mua/bán lẻ 1 con) để thuế bán 90% ra đúng số nguyên `1–4 Đ/lô`.
   - **T4 (4 loài):** lẻ `×1`, chịu thuế bán `90%` (`85–115 Đ`).
   - **T5 (5 loài Boss 32×32):** lẻ `×1`, **MIỄN THUẾ bán `0%` — trả đúng giá gốc** (`225.000–300.000 Đ`), có xác nhận 2 lần chống bấm nhầm & thông báo toàn server (`broadcastCorvusT5Sale`).

### Bảng giá mặc định của Corvus (`corvusItems`)
| Tier | Item ID | Tên hiển thị | Lô | Giá gốc/lô | Mua (0%) | Bán |
| :--- | :--- | :--- | :---: | :---: | :---: | :---: |
| T1 | `smp_fishing:climbing_perch` | Cá Rô Đồng | ×10 | 10 Đ | 10 Đ | 1 Đ (-90%) |
| T1 | `smp_fishing:river_carp` | Cá Chép Sông | ×10 | 10 Đ | 10 Đ | 1 Đ (-90%) |
| T1 | `smp_fishing:flagtail_fish` | Cá Đuôi Cờ | ×10 | 20 Đ | 20 Đ | 2 Đ (-90%) |
| T1 | `smp_fishing:silver_herring` | Cá Trích Bạc | ×10 | 20 Đ | 20 Đ | 2 Đ (-90%) |
| T2 | `smp_fishing:bluewing_flying_fish` | Cá Chuồn Cánh Xanh | ×10 | 20 Đ | 20 Đ | 2 Đ (-90%) |
| T2 | `smp_fishing:ebony_snakehead` | Cá Lóc Mun | ×10 | 20 Đ | 20 Đ | 2 Đ (-90%) |
| T2 | `smp_fishing:spotted_grouper` | Cá Mú Đốm | ×10 | 20 Đ | 20 Đ | 2 Đ (-90%) |
| T2 | `smp_fishing:electric_eel` | Cá Chình Điện | ×10 | 30 Đ | 30 Đ | 3 Đ (-90%) |
| T2 | `smp_fishing:mud_lanternfish` | Cá Đèn Lồng Bùn | ×10 | 30 Đ | 30 Đ | 3 Đ (-90%) |
| T3 | `smp_fishing:bluefin_tuna` | Cá Ngừ Vây Xanh | ×10 | 30 Đ | 30 Đ | 3 Đ (-90%) |
| T3 | `smp_fishing:glow_cavefish` | Cá Hang Phát Quang | ×10 | 30 Đ | 30 Đ | 3 Đ (-90%) |
| T3 | `smp_fishing:venom_stingray` | Cá Đuối Gai Độc | ×10 | 30 Đ | 30 Đ | 3 Đ (-90%) |
| T3 | `smp_fishing:frost_cod` | Cá Tuyết Băng Giá | ×10 | 40 Đ | 40 Đ | 4 Đ (-90%) |
| T3 | `smp_fishing:silver_swordfish` | Cá Kiếm Bạc | ×10 | 40 Đ | 40 Đ | 4 Đ (-90%) |
| T4 | `smp_fishing:golden_arowana` | Cá Rồng Hoàng Kim | ×1 | 850 Đ | 850 Đ | 85 Đ (-90%) |
| T4 | `smp_fishing:sawshark` | Cá Mập Mỏ Cưa | ×1 | 920 Đ | 920 Đ | 92 Đ (-90%) |
| T4 | `smp_fishing:obsidian_eel` | Lươn Hắc Diện | ×1 | 980 Đ | 980 Đ | 98 Đ (-90%) |
| T4 | `smp_fishing:storm_behemoth` | Thủy Quái Mùa Bão | ×1 | 1.150 Đ | 1.150 Đ | 115 Đ (-90%) |
| T5 | `smp_fishing:crimson_dragonfish` | Long Ngư Xích Huyết | ×1 | 225.000 Đ | 225.000 Đ | **225.000 Đ** (miễn thuế 0%) |
| T5 | `smp_fishing:golden_coral_king` | Hoàng Kim San Hô Vương | ×1 | 230.000 Đ | 230.000 Đ | **230.000 Đ** (miễn thuế 0%) |
| T5 | `smp_fishing:glacial_narwhal` | Kỳ Lân Băng Hà | ×1 | 240.000 Đ | 240.000 Đ | **240.000 Đ** (miễn thuế 0%) |
| T5 | `smp_fishing:thunderbolt_leviathan` | Thủy Lôi Leviathan | ×1 | 275.000 Đ | 275.000 Đ | **275.000 Đ** (miễn thuế 0%) |
| T5 | `smp_fishing:abyssal_ancient_fish` | U Minh Cổ Ngư | ×1 | 300.000 Đ | 300.000 Đ | **300.000 Đ** (miễn thuế 0%) |

> **Tự động nâng cấp config:** Khi chạy v1.1.0 trên server đã có `config/smp_market.json` từ v1.0.0, mod sẽ tự bổ sung `corvusItems`, `corvusTaxExemptIds`, `corvusTaxExemptPercent`, `broadcastCorvusT5Sale` và lưu lại file mà không ghi đè các thiết lập cũ.

## 3. Lệnh quản trị `/chomarket`
- `/chomarket info` — Xem tỷ lệ thuế, chế độ Huyền thoại Garmond và cấu hình miễn thuế T5 của Corvus.
- `/chomarket spawn malakor|garmond|margaret|corvus [tên tùy chỉnh]` *(OP 2)* — Triệu hồi NPC.
- `/chomarket remove` *(OP 2)* — Xóa NPC gần nhất trong bán kính 5 block.
- `/chomarket list` *(OP 2)* — Liệt kê NPC đang tải.
- `/chomarket tax <0..99>` *(OP 2)* — Đổi nóng thuế bán (mặc định `90`).
- `/chomarket buytax <0..100>` *(OP 2)* — Đổi nóng thuế mua (mặc định `0`).
- `/chomarket legmode <STANDARD_TAXED|REJECT>` *(OP 2)* — Đổi cách xử lý đồ Huyền thoại ngoài whitelist (Garmond).
- `/chomarket setquality <legendary|fine|standard|defect|clear>` *(OP 2)* — Gắn nhãn phẩm chất thử nghiệm lên món trên tay chính.
- `/chomarket reload` *(OP 2)* — Tải lại `config/smp_market.json`.

## 4. Tương thích nhận diện đồ rèn (`smp_forge`) & câu cá (`smp_fishing`)
- Garmond đọc trực tiếp các khóa NBT chuẩn (`SmpForgeQuality`, `ForgeQuality`, `forge_quality`, `quality`, `Quality`, `grade`, `Grade`) và `display.Lore`.
- Corvus gộp chung mọi cá cùng `itemId` bất kể `SmpForgeQuality`, `WeightKg`, `LengthCm`. Có thể thêm `smp_fishing:tangled_line` vào `corvusItems` trong `config/smp_market.json` nếu muốn thu mua Cước Rối.
- Không bắt buộc cài `smp_fishing` (đã khai báo trong `suggests`); nếu thiếu mod cá, các mặt hàng không tồn tại sẽ tự ẩn mà không gây crash.

## 5. Build file `.jar` bằng GitHub Actions
1. Giải nén zip và đẩy toàn bộ nội dung trong thư mục `smp-market-fabric-1.20.1/` lên GitHub repo (giữ nguyên thư mục ẩn `.github/workflows/build.yml`; nếu kéo thả web bị mất `.github`, tạo `.github/workflows/build.yml` và dán từ `smp-market-build.yml`).
2. Vào tab **Actions** → chạy workflow **Build SMP Market Mod (.jar)** → tải Artifact **`smp-market-1.20.1-jar`**.
3. Thả file `smp-market-1.1.0.jar` cùng `smp-currency-2.0.0.jar`, `smp-fishing-1.1.1.jar` và `fabric-api` vào thư mục `mods/` của cả server và client (MC 1.20.1).
