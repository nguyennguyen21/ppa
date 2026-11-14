package makko.dev.domain.enums;

public enum ActorType {
    human, ai,
    /**
     * Nhãn chưa xác định. Không được dùng để huấn luyện model.
     *
     * <p>Trước đây upload mặc định {@code human} khi client gửi actorType lạ
     * (ví dụ {@code STUDENT}), khiến file AI bị dạy như code người. Từ bản này
     * giá trị mặc định là {@code unknown} và {@code MlExportService} sẽ loại
     * các bản ghi này khỏi tập train/test.</p>
     */
    unknown
}

