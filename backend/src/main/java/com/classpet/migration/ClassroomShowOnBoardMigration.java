package com.classpet.migration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 为 classrooms 表补充 show_on_board 列。
 *
 * <p>Hibernate ddl-auto=update 对 SQLite 添加 NOT NULL 列偶尔会静默跳过，
 * 这里用 JdbcTemplate 手工确保列存在（带 DEFAULT 0）。
 */
@Component
@Order(Integer.MIN_VALUE + 1)
public class ClassroomShowOnBoardMigration implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(ClassroomShowOnBoardMigration.class);

    private final JdbcTemplate jdbcTemplate;

    public ClassroomShowOnBoardMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        ensureColumnExists("show_on_board",
                "ALTER TABLE classrooms ADD COLUMN show_on_board BOOLEAN DEFAULT 0");
    }

    private void ensureColumnExists(String columnName, String alterSql) {
        try {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM pragma_table_info('classrooms') WHERE name = ?",
                    Integer.class, columnName);
            if (count == null || count == 0) {
                jdbcTemplate.execute(alterSql);
                logger.info("班级看板迁移：已添加 {} 列", columnName);
            } else {
                logger.debug("班级看板迁移：列 {} 已存在，跳过", columnName);
            }
        } catch (Exception e) {
            logger.warn("班级看板迁移：检查列 {} 时异常（{}），继续启动", columnName, e.getMessage());
        }
    }
}