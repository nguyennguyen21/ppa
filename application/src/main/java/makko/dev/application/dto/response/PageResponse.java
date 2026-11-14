package makko.dev.application.dto.response;

import java.util.List;

/**
 * Phan hoi phan trang dung chung cho cac API danh sach.
 *
 * <p>Khong thay the cac endpoint danh sach cu (van tra ve {@code List}) de
 * khong pha vo client hien tai; day la endpoint bo sung.</p>
 *
 * @param items      du lieu cua trang hien tai
 * @param page       chi so trang (bat dau tu 0)
 * @param size       kich thuoc trang
 * @param totalItems tong so ban ghi
 * @param totalPages tong so trang
 * @param hasNext    con trang sau hay khong
 * @param <T>        kieu phan tu
 */
public record PageResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalItems,
        int totalPages,
        boolean hasNext
) {
    public static <T> PageResponse<T> of(List<T> items, int page, int size, long totalItems) {
        int safeSize = size <= 0 ? 1 : size;
        int totalPages = (int) Math.ceil((double) totalItems / safeSize);
        boolean hasNext = (long) (page + 1) * safeSize < totalItems;
        return new PageResponse<>(items, page, safeSize, totalItems, totalPages, hasNext);
    }
}
