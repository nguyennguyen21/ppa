package makko.dev.infrastructure.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Cac thay doi schema ma Hibernate {@code ddl-auto=update} khong tu lam duoc.
 *
 * <p>Hibernate chi them bang/cot moi, khong sua kieu ENUM da ton tai. Vi vay
 * khi bo sung nhan {@code unknown} cho {@code actor.actor_type}, can chay
 * {@code ALTER TABLE ... MODIFY COLUMN} mot cach tuong minh. Lop nay chay mot
 * lan luc khoi dong, idempotent, va khong lam mat du lieu.</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class DatabaseSchemaInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseSchemaInitializer.class);

    private final JdbcTemplate jdbcTemplate;

    public DatabaseSchemaInitializer(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        extendActorTypeEnum();
        ensureOriginLookupIndex();
    }

    /**
     * Bo sung {@code unknown} vao enum actor_type va doi default sang unknown.
     *
     * <p>Default cu la {@code human} chinh la nguon goc cua viec file AI bi gan
     * nhan human khi client gui actorType khong hop le.</p>
     */
    private void extendActorTypeEnum() {
        try {
            jdbcTemplate.execute(
                    "ALTER TABLE actor MODIFY COLUMN actor_type "
                            + "ENUM('human','ai','unknown') NOT NULL DEFAULT 'unknown'");
            log.info("Schema: actor.actor_type da ho tro 'unknown' (default unknown).");
        } catch (Exception e) {
            // Neu bang chua ton tai (lan dau chay tren DB trong) thi Hibernate se tao;
            // lan khoi dong sau se ALTER thanh cong. Khong lam fail ung dung.
            log.warn("Schema: khong the cap nhat actor.actor_type: {}", e.getMessage());
        }
    }

    /**
     * Index ho tro truy van "ban ghi moi nhat" cho tung snippet.
     * Unique constraint khong dat o day vi du lieu cu co the con ban ghi trung;
     * pipeline/online prediction da chu dong xoa ban ghi cu truoc khi ghi.
     */
    private void ensureOriginLookupIndex() {
        try {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.statistics "
                            + "WHERE table_schema = DATABASE() AND table_name = 'code_origin_classification' "
                            + "AND index_name = 'idx_origin_snippet_created'",
                    Integer.class);
            if (count != null && count == 0) {
                jdbcTemplate.execute(
                        "CREATE INDEX idx_origin_snippet_created "
                                + "ON code_origin_classification (codesnippets_id, created_at DESC, classification_id DESC)");
                log.info("Schema: da tao index idx_origin_snippet_created.");
            }
        } catch (Exception e) {
            log.warn("Schema: khong the tao index idx_origin_snippet_created: {}", e.getMessage());
        }
    }
}
