ALTER TABLE tb_blog
    MODIFY COLUMN shop_id BIGINT(20) NULL COMMENT '本地商铺id',
    ADD COLUMN place_provider VARCHAR(16) NULL COMMENT '地点来源，如 AMAP',
    ADD COLUMN place_id VARCHAR(64) NULL COMMENT '外部地点编号',
    ADD COLUMN place_name VARCHAR(255) NULL COMMENT '关联地点名称',
    ADD COLUMN place_address VARCHAR(512) NULL COMMENT '关联地点地址',
    ADD COLUMN place_longitude DECIMAL(10, 6) NULL COMMENT '关联地点经度',
    ADD COLUMN place_latitude DECIMAL(10, 6) NULL COMMENT '关联地点纬度';
