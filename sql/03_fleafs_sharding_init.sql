-- ============================================================
-- FleaFS 初始化 - 03 分库分表
-- 在 fleafs1~fleafs4 各创建 4 类 × 64 个分片号 = 256 张分表,
-- 四个分库合计 1024 张,表结构取自 02_fleafs_init.sql 建在
-- fleafs 库中的同名模板表(CREATE TABLE ... LIKE)
-- 分片规则(须与 flea-lib-split.xml / flea-table-split.xml 一致):
--   · 分片号 nn : fileId(或 tokenId)末两位,取值 00~ff
--   · 分库后缀   : parseInt(nn 末位, 16) % 4 + 1  →  1~4
--     即末位为 0/4/8/c 落 fleafs1,1/5/9/d 落 fleafs2,
--          2/6/a/e 落 fleafs3,3/7/b/f 落 fleafs4
--   · 表名       : flea_file_info_nn / flea_file_attr_nn /
--                  flea_file_version_nn / flea_token_info_nn
-- ⚠️ 分片号后缀必须小写:框架 TWO 规则返回小写,而旧脚本用
--    HEX() 生成大写(如 _0C)。Linux 下 lower_case_table_names=0
--    时表名区分大小写,大写后缀会导致运行期找不到表。
-- ⚠️ 含 DROP TABLE,重复执行会清空四个分库的全部文件数据
-- 前置:先执行 01_create_databases.sql 与 02_fleafs_init.sql
-- ============================================================
SET NAMES utf8;

USE `fleafs`;

DROP PROCEDURE IF EXISTS `create_fleafs_sharding_tables`;

DELIMITER $$
CREATE PROCEDURE `create_fleafs_sharding_tables`()
BEGIN
  DECLARE v_num     INT;      -- 分片号十进制值,0~255
  DECLARE v_lib     INT;      -- 分库后缀,1~4
  DECLARE v_i       INT;      -- 基础表序号,1~4
  DECLARE v_suffix  CHAR(2);  -- 小写两位十六进制分片号
  DECLARE v_base    VARCHAR(32);

  SET v_num = 0;
  WHILE v_num < 256 DO
    -- 分库路由:parseInt(末位, 16) % 4,等价于分片号对 4 取模
    SET v_lib = (v_num % 4) + 1;
    SET v_suffix = LOWER(LPAD(HEX(v_num), 2, '0'));
    SET v_i = 1;
    WHILE v_i <= 4 DO
      SET v_base = ELT(v_i, 'flea_file_attr', 'flea_file_info', 'flea_file_version', 'flea_token_info');
      SET @ddl = CONCAT('DROP TABLE IF EXISTS `fleafs', v_lib, '`.`', v_base, '_', v_suffix, '`');
      PREPARE stmt FROM @ddl;
      EXECUTE stmt;
      DEALLOCATE PREPARE stmt;
      SET @ddl = CONCAT('CREATE TABLE `fleafs', v_lib, '`.`', v_base, '_', v_suffix, '` LIKE `fleafs`.`', v_base, '`');
      PREPARE stmt FROM @ddl;
      EXECUTE stmt;
      DEALLOCATE PREPARE stmt;
      SET v_i = v_i + 1;
    END WHILE;
    SET v_num = v_num + 1;
  END WHILE;
END
$$

DELIMITER ;

CALL `create_fleafs_sharding_tables`();

DROP PROCEDURE IF EXISTS `create_fleafs_sharding_tables`;

-- ============================================================
-- 校验:每个分库的小写后缀分表应为 256 张
-- ============================================================
SELECT TABLE_SCHEMA AS '分库', COUNT(*) AS '分表数', 256 AS '预期'
  FROM information_schema.TABLES
 WHERE TABLE_SCHEMA IN ('fleafs1', 'fleafs2', 'fleafs3', 'fleafs4')
   AND TABLE_NAME REGEXP BINARY '_[0-9a-f]{2}$'
 GROUP BY TABLE_SCHEMA
 ORDER BY TABLE_SCHEMA;

-- 应为 0 行:分库里凡不以「_ + 两位小写十六进制」结尾的表都是残留(大写后缀来自旧脚本的 HEX 输出,Linux 下运行期取不到)
-- 注意不能写成 REGEXP '_[0-9A-F]{2}$':字符类里的 0-9 同样匹配纯数字后缀(如 _03),会把正常分表误报成残留
SELECT TABLE_SCHEMA AS '分库', TABLE_NAME AS '残留表'
  FROM information_schema.TABLES
 WHERE TABLE_SCHEMA IN ('fleafs1', 'fleafs2', 'fleafs3', 'fleafs4')
   AND TABLE_NAME NOT REGEXP BINARY '_[0-9a-f]{2}$';
