-- Requires the legacy schema snapshot and V2/V3 migrations.
-- Back up the database before running: MySQL DDL statements commit implicitly.

RENAME TABLE
    tb_shop TO tb_place,
    tb_shop_type TO tb_place_category,
    tb_blog TO tb_post,
    tb_blog_comments TO tb_post_comment;

ALTER TABLE tb_post
    CHANGE COLUMN shop_id local_place_id BIGINT(20) NULL COMMENT '本地点位ID',
    ADD COLUMN status TINYINT NOT NULL DEFAULT 0 COMMENT '0公开，2下架',
    ADD INDEX idx_post_status_created (status, create_time),
    ADD INDEX idx_post_user_created (user_id, create_time);

ALTER TABLE tb_post_comment
    CHANGE COLUMN blog_id post_id BIGINT(20) UNSIGNED NOT NULL COMMENT '动态ID',
    ADD INDEX idx_post_comment_post_status_created (post_id, status, create_time);

ALTER TABLE tb_user
    ADD COLUMN role VARCHAR(16) NOT NULL DEFAULT 'USER' COMMENT 'USER or ADMIN';

-- The legacy project kept only an aggregate like count and an optional Redis set.
-- That data cannot identify which user liked which post, so reset the aggregate
-- before switching to the authoritative relation table.
UPDATE tb_post SET liked = 0;

CREATE TABLE tb_post_like (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    post_id BIGINT UNSIGNED NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_post_like_user (post_id, user_id),
    KEY idx_post_like_user_created (user_id, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE tb_feed_outbox (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    post_id BIGINT UNSIGNED NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    status TINYINT NOT NULL DEFAULT 0 COMMENT '0待投递，1已投递',
    retry_count INT NOT NULL DEFAULT 0,
    next_retry_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_error VARCHAR(128) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_feed_outbox_post_user (post_id, user_id),
    KEY idx_feed_outbox_pending (status, next_retry_time, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE tb_post_report (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    post_id BIGINT UNSIGNED NOT NULL,
    reporter_id BIGINT UNSIGNED NOT NULL,
    reason VARCHAR(300) NOT NULL,
    status TINYINT NOT NULL DEFAULT 0 COMMENT '0待处理，1已处理',
    handled_by BIGINT UNSIGNED NULL,
    handled_at DATETIME NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_post_report_status_created (status, create_time),
    KEY idx_post_report_post (post_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
